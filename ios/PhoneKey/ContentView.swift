import CoreMotion
import HangulCore
import PhoneKeyHID
import SwiftUI

struct ContentView: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.verticalSizeClass) private var verticalSizeClass

    var body: some View {
        switch model.screen {
        case .settings: SettingsView()
        case .mouse: MouseView()
        case .keyboard:
            if verticalSizeClass == .compact { LandscapeView() } else { PortraitView() }
        }
    }
}

// MARK: Portrait: trackpad on top, then the key bar, then PhoneKey's Gboard-shaped keyboard

private struct PortraitView: View {
    @EnvironmentObject private var model: AppModel
    @State private var fnOn = false
    @State private var page = 0

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 10) {
                StatusDot(connected: model.isConnected)
                Text(model.status.text).font(.subheadline).lineLimit(1)
                    .onTapGesture { model.screen = .settings }
                Spacer()
                if model.notice != nil { Text("!").bold().foregroundColor(.red) }
                // Tells the app which language the receiver is in, if it got out of step; sends nothing.
                Button(model.receiverMode == .korean ? "한" : "A") { model.receiverMode = model.receiverMode.toggled }
                    .font(.body.bold())
                    .padding(.horizontal, 10).padding(.vertical, 4)
                    .background(Color(model.skin.specialFace)).foregroundColor(Color(model.skin.specialText))
                    .clipShape(RoundedRectangle(cornerRadius: 6))
                Button { model.screen = .settings } label: { Image(systemName: "gearshape") }
            }
            .foregroundColor(Color(model.skin.onBackground))
            .frame(height: 44)
            .padding(.horizontal, 12)

            Trackpad().padding(.horizontal, 8)
            Spacer().frame(height: 6)
            Keys(layout: fnOn ? KeyLayouts.specialFn : KeyLayouts.special, id: fnOn ? "specialFn" : "special", fnOn: fnOn) {
                if $0.kind == .fnToggle { fnOn.toggle() }
            }
            .frame(height: 88)
            // Same height on every page, so the keys don't jump when switching.
            Keys(layout: mainLayout, id: "main\(page)\(model.numberRow)") {
                if $0.kind == .page { page = $0.page }
            }
            .frame(height: 56 * CGFloat(model.numberRow ? 5 : 4))
            .padding(.bottom, 4)
        }
        .background(Color(model.skin.background).ignoresSafeArea())
    }

    private var mainLayout: KeyLayout {
        switch page {
        case 1: return KeyLayouts.gboardSymbols
        case 2: return KeyLayouts.gboardSymbols2
        default: return model.numberRow ? KeyLayouts.gboardLettersNumbers : KeyLayouts.gboardLetters
        }
    }
}

// MARK: Landscape: keys fill the screen, with the app's buttons in a rail on the notch side

/// A three-finger sideways swipe moves the trackpad: right → center (keys split) → none. Holding the
/// 🖱 switch turns the keys into a trackpad; sliding its knob up and letting go keeps it that way.
private struct LandscapeView: View {
    @EnvironmentObject private var model: AppModel
    @State private var page = 0
    @State private var fnOn = false
    @State private var placement: TrackpadPlacement?
    @State private var overlayHeld = false
    @State private var overlayLocked = false

    private static let centerTrackpadUnits = 5.0
    private static let splitGapUnits = 0.6
    private static let sideTrackpadShare = 1.0 / 3

    var body: some View {
        GeometryReader { geo in
            let leading = geo.safeAreaInsets.leading
            let trailing = geo.safeAreaInsets.trailing
            let railOnRight = trailing > leading
            let railWidth = max(railOnRight ? trailing : leading, 52)
            HStack(spacing: 0) {
                if !railOnRight { rail.frame(width: railWidth) }
                ZStack {
                    GeometryReader { area in keys(width: area.size.width) }
                        .opacity(overlay ? 0.25 : 1)
                    if overlay {
                        Trackpad(overlay: true, hint: overlayLocked ? "고정됨 · 🖱 스위치를 누르면 키보드로" : "🖱을 위로 밀면 고정", onSwipe: swipe)
                    }
                }
                .padding(6)
                if railOnRight { rail.frame(width: railWidth) }
            }
            .ignoresSafeArea()
        }
        .background(Color(model.skin.background).ignoresSafeArea())
        .statusBarHidden(true)
        .onAppear { placement = placement ?? model.trackpadPlacement }
    }

    private var overlay: Bool { overlayHeld || overlayLocked }
    private var current: TrackpadPlacement { placement ?? model.trackpadPlacement }

    private func swipe(_ direction: Int) {
        model.releaseKeys()
        placement = current.stepped(direction)
    }

    private var rail: some View {
        let skin = model.skin
        return VStack(spacing: 8) {
            // Settings, with the connection light on it.
            RailButton(skin: skin) { model.screen = .settings } content: {
                Image(systemName: "gearshape").foregroundColor(Color(skin.keyText))
                StatusDot(connected: model.isConnected)
            }
            RailButton(skin: skin) {
                model.releaseKeys()
                page = 0
                fnOn = false
                model.landscapeLayout = model.landscapeLayout.next
            } content: {
                Image(systemName: "keyboard").foregroundColor(Color(skin.keyText))
                Text(model.landscapeLayout.shortLabel).font(.system(size: 9)).foregroundColor(Color(skin.keyText))
            }
            RailButton(skin: skin, active: fnOn) {
                model.releaseKeys()
                fnOn.toggle()
            } content: {
                Text("Fn").font(.system(size: 15, weight: .semibold)).foregroundColor(Color(fnOn ? skin.specialText : skin.keyText))
            }
            // The camera sits in the middle of this edge.
            Spacer()
            TrackpadSwitch(locked: overlayLocked) { held in
                if held { model.releaseKeys() }
                overlayHeld = held
            } onLock: { overlayLocked = $0 }
        }
        .padding(.horizontal, 4)
        .padding(.vertical, 8)
    }

    @ViewBuilder
    private func keys(width: CGFloat) -> some View {
        let full = model.landscapeLayout == .full || model.landscapeLayout == .splitFull
        let splitType = model.landscapeLayout == .splitFull || model.landscapeLayout == .splitPhone
        let single: KeyLayout = fnOn ? KeyLayouts.function : full ? KeyLayouts.full : page == 1 ? KeyLayouts.phoneSymbols : KeyLayouts.phoneLetters
        let halves: (KeyLayout, KeyLayout) = fnOn ? KeyLayouts.splitFunction : full ? (KeyLayouts.splitLeft, KeyLayouts.splitRight)
            : page == 1 ? KeyLayouts.splitPhoneSymbols : KeyLayouts.splitPhoneLetters
        let name = "\(model.landscapeLayout.rawValue)\(page)\(fnOn)"
        // A trackpad in the center splits any keyboard.
        let split = splitType || current == .center
        let onAppKey: (KeyDef) -> Void = { if $0.kind == .page { model.releaseKeys(); page = $0.page } }
        if split {
            let (left, right) = halves
            let middle = current == .center ? Self.centerTrackpadUnits : Self.splitGapUnits
            let keyUnits = left.maxUnits + right.maxUnits + Self.splitGapUnits
            let side = current == .right ? keyUnits * Self.sideTrackpadShare : 0
            let unit = width / (left.maxUnits + right.maxUnits + middle + side)
            HStack(spacing: 0) {
                Keys(layout: left, id: name + "L", gap: 4, onAppKey: onAppKey, onSwipe: swipe).frame(width: unit * left.maxUnits)
                if current == .center {
                    Trackpad(onSwipe: swipe).padding(.horizontal, 8).padding(.vertical, 4).frame(width: unit * middle)
                } else {
                    Spacer().frame(width: unit * middle)
                }
                Keys(layout: right, id: name + "R", gap: 4, onAppKey: onAppKey, onSwipe: swipe).frame(width: unit * right.maxUnits)
                if current == .right { Trackpad(onSwipe: swipe).padding(.leading, 8).padding(.vertical, 4) }
            }
        } else {
            let side = current == .right ? single.maxUnits * Self.sideTrackpadShare : 0
            let unit = width / (single.maxUnits + side)
            HStack(spacing: 0) {
                Keys(layout: single, id: name, gap: 4, onAppKey: onAppKey, onSwipe: swipe).frame(width: unit * single.maxUnits)
                if current == .right { Trackpad(onSwipe: swipe).padding(.leading, 8).padding(.vertical, 4) }
            }
        }
    }
}

private struct RailButton<Content: View>: View {
    let skin: Skin
    var active = false
    let action: () -> Void
    @ViewBuilder let content: () -> Content

    var body: some View {
        Button(action: action) {
            VStack(spacing: 3) { content() }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
                .background(RoundedRectangle(cornerRadius: 10).fill(Color(active ? skin.accent : skin.modFace)))
        }
        .buttonStyle(.plain)
    }
}

/// A toggle switch standing on end. Held: the keys are a trackpad. Slide the knob up and let go there
/// to lock it (green); slide back down before letting go to not lock. Tap it while locked to unlock.
private struct TrackpadSwitch: View {
    @EnvironmentObject private var model: AppModel
    let locked: Bool
    let onHold: (Bool) -> Void
    let onLock: (Bool) -> Void

    @State private var tracking = false
    @State private var unlocking = false
    @State private var pressed = false
    @State private var progress: CGFloat = 0

    private static let lockSlide: CGFloat = 48

    var body: some View {
        GeometryReader { g in
            let knob = g.size.width - 8
            let travel = g.size.height - knob - 8
            let position = pressed ? progress : (locked ? 1 : 0)
            ZStack(alignment: .top) {
                Capsule().fill(position >= 1 ? Color(red: 0.2, green: 0.78, blue: 0.35) : Color(model.skin.dark ? UIColor.rgb(0x48484A) : UIColor.rgb(0xC7C7CC)))
                Circle().fill(Color.white)
                    .frame(width: knob, height: knob)
                    .overlay(Text(position >= 1 ? "🔒" : "🖱").font(.system(size: 16)))
                    .offset(y: 4 + travel * (1 - position))
                    .animation(.easeOut(duration: 0.12), value: position)
            }
            .contentShape(Capsule())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        if !tracking {
                            tracking = true
                            model.feedback.button()
                            if locked {
                                unlocking = true
                                onLock(false)
                                return
                            }
                            pressed = true
                            progress = 0
                            onHold(true)
                        }
                        guard pressed else { return }
                        let next = min(max(-value.translation.height / Self.lockSlide, 0), 1)
                        if (next >= 1) != (progress >= 1) { model.feedback.tick() }
                        progress = next
                    }
                    .onEnded { _ in
                        defer { tracking = false }
                        if unlocking {
                            unlocking = false
                            return
                        }
                        let lock = progress >= 1
                        pressed = false
                        progress = 0
                        onHold(false)
                        if lock { onLock(true) }
                    }
            )
        }
        .frame(height: 112)
    }
}

// MARK: Mouse: the phone held like a mouse, moved by turning the wrist

private struct MouseView: View {
    @EnvironmentObject private var model: AppModel
    @State private var paused = false
    @State private var motion = CMMotionManager()
    @State private var gyro = GyroMouse()

    var body: some View {
        let skin = model.skin
        VStack(spacing: 10) {
            HStack(spacing: 8) {
                StatusDot(connected: model.isConnected)
                Text("에어 마우스").foregroundColor(Color(skin.onBackground))
                Spacer()
                Button(paused ? "다시 움직이기" : "일시정지") { paused.toggle() }.buttonStyle(.bordered)
                Button("나가기") { model.screen = .settings }.buttonStyle(.borderedProminent)
            }
            if !motion.isGyroAvailable {
                Text("이 폰에는 자이로 센서가 없어 커서를 움직일 수 없습니다.").foregroundColor(.red)
            }
            // The front of the "mouse": where the fingers rest.
            HStack(spacing: 8) {
                MouseButton(label: "왼쪽 클릭", button: MouseReport.left)
                ScrollWheel().frame(width: 72)
                MouseButton(label: "오른쪽 클릭", button: MouseReport.right)
            }
            .frame(maxHeight: .infinity)
            // Touches here do nothing, so the hand can rest on the screen.
            Text(paused ? "일시정지됨\n\n위의 [다시 움직이기]를 누르세요"
                 : "손바닥 받침\n눌러도 아무 동작도 하지 않습니다\n\n화면이 위로, 윗부분이 앞으로 가게 쥐고\n손목을 좌우로 돌리면 좌우로,\n앞을 들었다 내리면 위아래로 움직입니다")
                .multilineTextAlignment(.center)
                .font(.system(size: 14))
                .foregroundColor(Color(skin.padText))
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(RoundedRectangle(cornerRadius: 24).fill(Color(skin.padFace)))
                .overlay(RoundedRectangle(cornerRadius: 24).stroke(Color(skin.padEdge)))
                .contentShape(Rectangle())
                .onTapGesture {}
                .layoutPriority(1.2)
        }
        .padding(10)
        .background(Color(skin.background).ignoresSafeArea())
        .onAppear {
            AppDelegate.lock(.portrait)
            start()
        }
        .onDisappear {
            motion.stopGyroUpdates()
            AppDelegate.lock(.allButUpsideDown)
        }
        .onChange(of: paused) { paused in if paused { motion.stopGyroUpdates() } else { start() } }
    }

    private func start() {
        guard motion.isGyroAvailable, !paused else { return }
        gyro.sensitivity = model.gyroSensitivity
        motion.gyroUpdateInterval = 1.0 / 60
        var last: TimeInterval?
        motion.startGyroUpdates(to: .main) { data, _ in
            guard let data else { return }
            defer { last = data.timestamp }
            guard let previous = last else { return }
            let move = gyro.update(rateX: data.rotationRate.x, rateZ: data.rotationRate.z, dt: data.timestamp - previous)
            if move.dx != 0 || move.dy != 0 { model.mouseMove(dx: move.dx, dy: move.dy) }
        }
    }
}

/// Held down while touched, so a drag works: hold, then turn the wrist.
private struct MouseButton: View {
    @EnvironmentObject private var model: AppModel
    let label: String
    let button: Int
    @State private var pressed = false

    var body: some View {
        Text(label)
            .foregroundColor(Color(model.skin.keyText))
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(RoundedRectangle(cornerRadius: 20).fill(Color(pressed ? model.skin.keyPressed : model.skin.modFace)))
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { _ in
                        guard !pressed else { return }
                        pressed = true
                        model.mousePress(button)
                        model.feedback.button()
                    }
                    .onEnded { _ in
                        pressed = false
                        model.mouseRelease(button)
                    }
            )
    }
}

/// Drag up or down to scroll; a tap is a middle click.
private struct ScrollWheel: View {
    @EnvironmentObject private var model: AppModel
    @State private var last: CGFloat?
    @State private var travelled: CGFloat = 0
    @State private var steps: CGFloat = 0

    var body: some View {
        ZStack(alignment: .bottom) {
            Capsule().fill(Color(model.skin.keyFace))
            Capsule().stroke(Color(model.skin.padEdge))
            Text("스크롤").font(.system(size: 11)).foregroundColor(Color(model.skin.keySubText)).padding(.bottom, 8)
        }
        .gesture(
            DragGesture(minimumDistance: 0)
                .onChanged { value in
                    let y = value.translation.height
                    let dy = y - (last ?? y)
                    last = y
                    travelled += abs(dy)
                    model.mouseScroll(dx: 0, dy: dy)
                    steps += dy
                    if abs(steps) >= 14 {
                        steps = 0
                        model.feedback.tick()
                    }
                }
                .onEnded { _ in
                    if travelled < 8 {
                        model.mouseClick(MouseReport.middle)
                        model.feedback.button()
                    }
                    last = nil
                    travelled = 0
                    steps = 0
                }
        )
    }
}

// MARK: Settings

private struct SettingsView: View {
    @EnvironmentObject private var model: AppModel

    var body: some View {
        NavigationView {
            Form {
                Section {
                    HStack { Spacer(); KeycapLogo(); Spacer() }
                }
                .listRowBackground(Color.clear)
                Section("연결") {
                    HStack {
                        StatusDot(connected: model.isConnected)
                        Text(model.status.text)
                    }
                    Text("수신 기기의 설정 > 블루투스에서 \"톡닥\"을 찾아 페어링하세요. 이 화면을 연 채로 두면 찾기 쉽습니다.")
                        .font(.footnote)
                    Button("블루투스 다시 시작") { model.restartBluetooth() }
                    if let notice = model.notice { Text(notice).foregroundColor(.red) }
                }
                Section {
                    Picker("수신 기기", selection: $model.hostOS) {
                        ForEach(HostOS.allCases, id: \.self) { Text($0.label).tag($0) }
                    }
                    .pickerStyle(.segmented)
                    Picker("수신기의 현재 입력 언어", selection: $model.receiverMode) {
                        Text("한글").tag(InputMode.korean)
                        Text("English").tag(InputMode.english)
                    }
                    .pickerStyle(.segmented)
                } header: {
                    Text("수신 기기")
                } footer: {
                    Text("Mac을 고르면 ⌃ ⌥ ⌘ 배열로 바뀌고, 한/영 키는 Mac의 입력 소스 전환(Ctrl+Space)을 보냅니다. 입력 언어는 키 표시를 수신기에 맞추는 용도입니다(키는 보내지 않습니다).")
                }
                Section {
                    Text("• Galaxy: 설정 > 일반 > 물리 키보드 > 화면 키보드 표시\n• 다른 Android: 설정 > 시스템 > 키보드 > 물리 키보드 > 화면 키보드 사용").font(.footnote)
                } header: {
                    Text("수신 기기의 화면 키보드")
                } footer: {
                    Text("블루투스 키보드가 연결된 동안 화면 키보드를 띄울지는 수신 기기가 정합니다(실물 키보드도 같습니다). 메뉴 이름은 기기마다 조금 다를 수 있으니 설정 검색에서 '물리 키보드'를 찾아보세요.")
                }
                Section("스킨") {
                    Picker("스킨", selection: $model.skin) {
                        ForEach(Skin.all) { Text($0.name).tag($0) }
                    }
                    .pickerStyle(.segmented)
                }
                Section {
                    Toggle("키 소리", isOn: $model.keySound)
                    Toggle("햅틱", isOn: $model.haptics)
                } header: {
                    Text("키 반응")
                } footer: {
                    Text("무음 모드에서는 소리가 나지 않습니다. 기계식 스킨은 기계식 스위치 소리입니다.")
                }
                Section {
                    Toggle("숫자 줄", isOn: $model.numberRow)
                } header: {
                    Text("세로 모드 키보드")
                } footer: {
                    Text("스페이스바를 누른 채 좌우로 밀면 커서가 움직입니다.")
                }
                Section {
                    Picker("키보드", selection: $model.landscapeLayout) {
                        ForEach(LandscapeLayout.allCases, id: \.self) { Text($0.label).tag($0) }
                    }
                    Picker("트랙패드 기본 위치", selection: $model.trackpadPlacement) {
                        ForEach(TrackpadPlacement.allCases, id: \.self) { Text($0.label).tag($0) }
                    }
                } header: {
                    Text("가로 모드 키보드")
                } footer: {
                    Text("가로 화면에서 세 손가락으로 옆으로 쓸면 트랙패드가 오른쪽 → 가운데(키보드 분할) → 없음 순서로 바뀝니다. 가장자리의 🖱 스위치를 누르고 있는 동안은 키보드 전체가 트랙패드가 되고, 손잡이를 위로 밀고 떼면 고정됩니다. ⌨ 버튼은 키보드 종류, Fn 버튼은 F1~F12·PgUp 같은 기능 키를 엽니다.")
                }
                Section("트랙패드") {
                    VStack(alignment: .leading) {
                        Text("속도 \(String(format: "%.1f", model.sensitivity))×")
                        Slider(value: $model.sensitivity, in: 0.3...3)
                    }
                    Toggle("자연스러운 스크롤", isOn: $model.naturalScroll)
                }
                Section {
                    VStack(alignment: .leading) {
                        Text("감도 \(String(format: "%.1f", model.gyroSensitivity))×")
                        Slider(value: $model.gyroSensitivity, in: 0.3...3)
                    }
                } header: {
                    Text("마우스 모드")
                } footer: {
                    Text("폰을 화면이 위로, 윗부분이 앞으로 가게 쥐고 손목을 좌우로 돌리거나 앞쪽을 들었다 내려서 움직입니다.")
                }
                Section("테스트") {
                    HStack {
                        Button("a") { model.sendTest("a") }
                        Spacer()
                        Button("한글") { model.sendTest("한글 ") }
                        Spacer()
                        Button("안녕하세요") { model.sendTest("안녕하세요 ") }
                    }
                    .buttonStyle(.borderless)
                    Text("보낸 키: \(model.sentLog)").font(.footnote)
                    Text("입력한 내용은 저장하거나 인터넷으로 보내지 않습니다.").font(.footnote)
                }
            }
            .navigationTitle("")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItemGroup(placement: .navigationBarTrailing) {
                    Button("마우스로") { model.screen = .mouse }
                    Button("키보드로") { model.screen = .keyboard }.font(.body.bold())
                }
            }
        }
        .navigationViewStyle(.stack)
    }
}

// MARK: Pieces

private struct StatusDot: View {
    let connected: Bool

    var body: some View {
        Circle().fill(connected ? Color(red: 0.18, green: 0.71, blue: 0.49) : Color(red: 0.9, green: 0.28, blue: 0.3))
            .frame(width: 10, height: 10)
    }
}

/// `id` names the layout, so the view only swaps keys (and lets go of held ones) when it really changes.
private struct Keys: UIViewRepresentable {
    @EnvironmentObject private var model: AppModel
    let layout: KeyLayout
    let id: String
    var gap: CGFloat = 2.5
    var fnOn = false
    var onAppKey: (KeyDef) -> Void = { _ in }
    var onSwipe: (Int) -> Void = { _ in }

    final class Coordinator {
        var shown = ""
    }

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIView(context: Context) -> KeysView { KeysView(layout: layout) }

    func updateUIView(_ view: KeysView, context: Context) {
        let name = id + (model.mac ? "·mac" : "")
        if context.coordinator.shown != name {
            context.coordinator.shown = name
            view.layout = model.mac ? layout.forMac() : layout
        }
        let model = model
        let onAppKey = onAppKey
        view.onDown = { model.keyDown($0) }
        view.onUp = { key in
            model.keyUp(key)
            if key.code == 0 { onAppKey(key) }
        }
        view.onSwipe = onSwipe
        view.feedback = model.feedback
        view.skin = model.skin
        view.koreanLabels = model.receiverMode == .korean
        view.activeModifiers = model.activeModifiers
        view.capsOn = model.capsOn
        view.fnOn = fnOn
        view.keyGap = gap
    }
}

private struct Trackpad: UIViewRepresentable {
    @EnvironmentObject private var model: AppModel
    var overlay = false
    var hint = ""
    var onSwipe: (Int) -> Void = { _ in }

    func makeUIView(context: Context) -> TrackpadUIView { TrackpadUIView(frame: .zero) }

    func updateUIView(_ view: TrackpadUIView, context: Context) {
        view.model = model
        view.skin = model.skin
        view.sensitivity = model.sensitivity
        view.overlay = overlay
        view.overlayHint = hint
        view.onSwipe = onSwipe
    }
}
