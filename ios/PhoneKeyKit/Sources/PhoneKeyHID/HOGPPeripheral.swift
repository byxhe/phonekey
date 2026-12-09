import CoreBluetooth
import Foundation
import os

/// What hosts ask of the peripheral, for diagnosing pairing: unified log (subsystem com.phonekey)
/// and stdout, which `devicectl device process launch --console` shows.
private enum log {
    private static let logger = Logger(subsystem: "com.phonekey", category: "hogp")

    static func notice(_ message: String) {
        logger.notice("\(message, privacy: .public)")
        print("[hogp] \(message)")
    }

    static func error(_ message: String) {
        logger.error("\(message, privacy: .public)")
        print("[hogp] error: \(message)")
    }
}

/// Makes this device a Bluetooth LE HID keyboard + mouse (HID over GATT), which Android, Windows
/// and macOS accept with no app on their side.
///
/// iOS has no public HID device role and refuses SIG-reserved services given as 16-bit UUIDs
/// (`CBError.uuidNotAllowed`), so every UUID here is written in its full 128-bit form. That is an
/// undocumented gap other App Store apps rely on, not an API promise: if a future iOS closes it,
/// `status` becomes `.failed` with the system's reason.
public final class HOGPPeripheral: NSObject {
    public enum Status: Equatable {
        case starting
        case poweredOff
        case unauthorized
        case unsupported
        /// Waiting for a receiver to pair or reconnect.
        case advertising
        /// Receivers subscribed to keyboard input.
        case connected(count: Int)
        case failed(String)
    }

    public var onStatus: ((Status) -> Void)?
    /// Keyboard LEDs the receiver set (bit 1 is Caps Lock).
    public var onLEDs: ((UInt8) -> Void)?
    public private(set) var status: Status = .starting {
        didSet { if status != oldValue { onStatus?(status) } }
    }

    private let name: String
    private var manager: CBPeripheralManager?
    private var servicesToAdd: [CBMutableService] = []
    private var keyboardInput: CBMutableCharacteristic?
    private var mouseInput: CBMutableCharacteristic?
    private var touchInput: CBMutableCharacteristic?
    private var ledOutput: CBMutableCharacteristic?
    private var keyboardSubscribers = Set<UUID>()
    private var mouseSubscribers = Set<UUID>()
    /// Reports waiting for the transmit queue, in order.
    private var pending: [(CBMutableCharacteristic, Data)] = []
    private var lastKeyboard = Data(KeyboardReport.release)
    private var lastMouse = Data(MouseReport.of(buttons: 0))
    private var leds: UInt8 = 0

    public init(name: String = "톡닥") {
        self.name = name
        super.init()
    }

    public func start() {
        if let manager {
            if manager.state == .poweredOn && !manager.isAdvertising && keyboardSubscribers.isEmpty { advertise() }
            return
        }
        manager = CBPeripheralManager(delegate: self, queue: .main, options: [CBPeripheralManagerOptionShowPowerAlertKey: true])
    }

    public func stop() {
        manager?.stopAdvertising()
        manager?.removeAllServices()
        manager = nil
        keyboardSubscribers.removeAll()
        mouseSubscribers.removeAll()
        pending.removeAll()
        status = .starting
    }

    public func sendKeyboard(_ report: [UInt8]) {
        lastKeyboard = Data(report)
        guard !keyboardSubscribers.isEmpty, let keyboardInput else { return }
        send(Data(report), on: keyboardInput)
    }

    public func sendMouse(_ report: [UInt8]) {
        guard !mouseSubscribers.isEmpty, let mouseInput else { return }
        send(Data(report), on: mouseInput)
    }

    private func send(_ data: Data, on characteristic: CBMutableCharacteristic) {
        guard let manager else { return }
        if pending.isEmpty && manager.updateValue(data, for: characteristic, onSubscribedCentrals: nil) { return }
        pending.append((characteristic, data))
        if pending.count > Self.maxPending { pending.removeFirst(pending.count - Self.maxPending) }
    }

    private func advertise() {
        manager?.startAdvertising([
            CBAdvertisementDataLocalNameKey: name,
            CBAdvertisementDataServiceUUIDsKey: [UUIDs.hid],
        ])
    }

    private func updateConnectionStatus() {
        if keyboardSubscribers.isEmpty {
            status = .advertising
            if manager?.isAdvertising == false { advertise() }
        } else {
            status = .connected(count: keyboardSubscribers.count)
        }
    }

    // MARK: GATT

    private enum UUIDs {
        /// The full 128-bit form of a Bluetooth SIG 16-bit UUID; the short form is refused (see the class comment).
        static func sig(_ short: String) -> CBUUID { CBUUID(string: "0000\(short)-0000-1000-8000-00805F9B34FB") }

        static let hid = sig("1812")
        static let reportMap = sig("2A4B")
        static let hidInformation = sig("2A4A")
        static let controlPoint = sig("2A4C")
        static let report = sig("2A4D")
        static let protocolMode = sig("2A4E")
        static let reportReference = sig("2908")
        static let deviceInformation = sig("180A")
        static let manufacturerName = sig("2A29")
        static let pnpID = sig("2A50")
        static let battery = sig("180F")
        static let batteryLevel = sig("2A19")
    }

    private static let maxPending = 512
    private static let inputReport: UInt8 = 1
    private static let outputReport: UInt8 = 2

    private func makeServices() -> [CBMutableService] {
        // Reading HID data requires an encrypted, bonded link, as HOGP hosts expect.
        let secureRead: CBAttributePermissions = [.readEncryptionRequired]
        let secureReadWrite: CBAttributePermissions = [.readEncryptionRequired, .writeEncryptionRequired]

        func characteristic(_ type: CBUUID, _ properties: CBCharacteristicProperties, _ permissions: CBAttributePermissions) -> CBMutableCharacteristic {
            // No static values: every read is answered in didReceiveRead, so values can change and long reads work.
            CBMutableCharacteristic(type: type, properties: properties, value: nil, permissions: permissions)
        }
        func report(id: UInt8, type: UInt8, _ properties: CBCharacteristicProperties, _ permissions: CBAttributePermissions) -> CBMutableCharacteristic {
            let c = characteristic(UUIDs.report, properties, permissions)
            c.descriptors = [CBMutableDescriptor(type: UUIDs.reportReference, value: Data([id, type]))]
            return c
        }

        let keyboard = report(id: ReportDescriptor.keyboardID, type: Self.inputReport, [.read, .notify], secureRead)
        let mouse = report(id: ReportDescriptor.mouseID, type: Self.inputReport, [.read, .notify], secureRead)
        let touch = report(id: ReportDescriptor.touchID, type: Self.inputReport, [.read, .notify], secureRead)
        let leds = report(id: ReportDescriptor.keyboardID, type: Self.outputReport, [.read, .write, .writeWithoutResponse], secureReadWrite)
        keyboardInput = keyboard
        mouseInput = mouse
        touchInput = touch
        ledOutput = leds

        let hid = CBMutableService(type: UUIDs.hid, primary: true)
        hid.characteristics = [
            characteristic(UUIDs.hidInformation, [.read], secureRead),
            characteristic(UUIDs.reportMap, [.read], secureRead),
            characteristic(UUIDs.protocolMode, [.read, .writeWithoutResponse], secureReadWrite),
            characteristic(UUIDs.controlPoint, [.writeWithoutResponse], [.writeEncryptionRequired]),
            keyboard, mouse, touch, leds,
        ]
        let info = CBMutableService(type: UUIDs.deviceInformation, primary: true)
        info.characteristics = [
            characteristic(UUIDs.manufacturerName, [.read], [.readable]),
            characteristic(UUIDs.pnpID, [.read], [.readable]),
        ]
        let battery = CBMutableService(type: UUIDs.battery, primary: true)
        battery.characteristics = [characteristic(UUIDs.batteryLevel, [.read, .notify], [.readable])]
        return [battery, info, hid]
    }

    private func value(for characteristic: CBCharacteristic) -> Data? {
        if characteristic === keyboardInput { return lastKeyboard }
        if characteristic === mouseInput { return lastMouse }
        if characteristic === touchInput { return Data([0, 0, 0, 0, 0]) }
        if characteristic === ledOutput { return Data([leds]) }
        switch characteristic.uuid {
        case UUIDs.reportMap: return Data(ReportDescriptor.bytes)
        // bcdHID 1.11, no country code, flags: normally connectable.
        case UUIDs.hidInformation: return Data([0x11, 0x01, 0x00, 0x02])
        // Report protocol, never boot.
        case UUIDs.protocolMode: return Data([0x01])
        case UUIDs.manufacturerName: return Data("Tokdak".utf8)
        // USB vendor ID source, pid.codes VID 0x1209, PID 0x0001, version 1.
        case UUIDs.pnpID: return Data([0x02, 0x09, 0x12, 0x01, 0x00, 0x01, 0x00])
        case UUIDs.batteryLevel: return Data([100])
        default: return nil
        }
    }
}

extension HOGPPeripheral: CBPeripheralManagerDelegate {
    public func peripheralManagerDidUpdateState(_ peripheral: CBPeripheralManager) {
        log.notice("state \(peripheral.state.rawValue)")
        switch peripheral.state {
        case .poweredOn:
            peripheral.removeAllServices()
            servicesToAdd = makeServices()
            addNextService()
        case .poweredOff: status = .poweredOff
        case .unauthorized: status = .unauthorized
        case .unsupported: status = .unsupported
        default: status = .starting
        }
    }

    private func addNextService() {
        if let next = servicesToAdd.first {
            manager?.add(next)
        } else {
            updateConnectionStatus()
        }
    }

    public func peripheralManager(_ peripheral: CBPeripheralManager, didAdd service: CBService, error: Error?) {
        if let error {
            log.error("add \(service.uuid.uuidString) failed: \(error.localizedDescription)")
            status = .failed("블루투스 HID 서비스를 등록하지 못했습니다: \(error.localizedDescription)")
            return
        }
        log.notice("added \(service.uuid.uuidString)")
        servicesToAdd.removeFirst()
        addNextService()
    }

    public func peripheralManagerDidStartAdvertising(_ peripheral: CBPeripheralManager, error: Error?) {
        log.notice("advertising \(error?.localizedDescription ?? "ok")")
        if let error { status = .failed("광고를 시작하지 못했습니다: \(error.localizedDescription)") }
    }

    public func peripheralManager(_ peripheral: CBPeripheralManager, didReceiveRead request: CBATTRequest) {
        log.notice("read \(request.characteristic.uuid.uuidString) offset \(request.offset) known \(self.value(for: request.characteristic) != nil)")
        guard let value = value(for: request.characteristic) else {
            peripheral.respond(to: request, withResult: .attributeNotFound)
            return
        }
        guard request.offset <= value.count else {
            peripheral.respond(to: request, withResult: .invalidOffset)
            return
        }
        request.value = value.subdata(in: request.offset..<value.count)
        peripheral.respond(to: request, withResult: .success)
    }

    public func peripheralManager(_ peripheral: CBPeripheralManager, didReceiveWrite requests: [CBATTRequest]) {
        for r in requests { log.notice("write \(r.characteristic.uuid.uuidString) \(r.value?.map { String(format: "%02X", $0) }.joined() ?? "")") }
        for request in requests where request.characteristic === ledOutput {
            if let byte = request.value?.first {
                leds = byte
                onLEDs?(byte)
            }
        }
        // Protocol Mode and Control Point writes need no action: we only speak report protocol.
        if let first = requests.first { peripheral.respond(to: first, withResult: .success) }
    }

    public func peripheralManager(_ peripheral: CBPeripheralManager, central: CBCentral, didSubscribeTo characteristic: CBCharacteristic) {
        log.notice("subscribe \(characteristic.uuid.uuidString) keyboard \(characteristic === self.keyboardInput) mouse \(characteristic === self.mouseInput)")
        if characteristic === keyboardInput {
            keyboardSubscribers.insert(central.identifier)
            peripheral.stopAdvertising()
            // Hosts expect a current report as soon as they subscribe.
            send(lastKeyboard, on: keyboardInput!)
        } else if characteristic === mouseInput {
            mouseSubscribers.insert(central.identifier)
            send(lastMouse, on: mouseInput!)
        }
        updateConnectionStatus()
    }

    public func peripheralManager(_ peripheral: CBPeripheralManager, central: CBCentral, didUnsubscribeFrom characteristic: CBCharacteristic) {
        log.notice("unsubscribe \(characteristic.uuid.uuidString)")
        if characteristic === keyboardInput { keyboardSubscribers.remove(central.identifier) }
        if characteristic === mouseInput { mouseSubscribers.remove(central.identifier) }
        updateConnectionStatus()
    }

    public func peripheralManagerIsReady(toUpdateSubscribers peripheral: CBPeripheralManager) {
        while let (characteristic, data) = pending.first {
            guard peripheral.updateValue(data, for: characteristic, onSubscribedCentrals: nil) else { return }
            pending.removeFirst()
        }
    }
}
