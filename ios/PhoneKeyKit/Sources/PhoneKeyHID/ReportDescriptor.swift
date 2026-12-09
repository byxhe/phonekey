/// The HID report descriptor: keyboard = report 1, mouse = report 2, touch screen = report 3.
/// Same bytes as spec/hid-report-descriptor.hex (checked by a test) and ReportDescriptor.kt, which
/// explains the choices.
public enum ReportDescriptor {
    public static let keyboardID: UInt8 = 1
    public static let mouseID: UInt8 = 2
    public static let touchID: UInt8 = 3

    public static let bytes: [UInt8] = [
        // Keyboard
        0x05, 0x01,         // Usage Page (Generic Desktop)
        0x09, 0x06,         // Usage (Keyboard)
        0xA1, 0x01,         // Collection (Application)
        0x85, 0x01,         // Report ID
        0x05, 0x07,         // Usage Page (Keyboard/Keypad)
        0x19, 0xE0,         // Usage Minimum (Left Control)
        0x29, 0xE7,         // Usage Maximum (Right GUI)
        0x15, 0x00,         // Logical Minimum (0)
        0x25, 0x01,         // Logical Maximum (1)
        0x75, 0x01,         // Report Size (1)
        0x95, 0x08,         // Report Count (8)
        0x81, 0x02,         // Input (Data, Variable, Absolute): modifiers
        0x95, 0x01,         // Report Count (1)
        0x75, 0x08,         // Report Size (8)
        0x81, 0x01,         // Input (Constant): reserved
        0x95, 0x05,         // Report Count (5)
        0x75, 0x01,         // Report Size (1)
        0x05, 0x08,         // Usage Page (LEDs)
        0x19, 0x01,         // Usage Minimum (Num Lock)
        0x29, 0x05,         // Usage Maximum (Kana)
        0x91, 0x02,         // Output (Data, Variable, Absolute)
        0x95, 0x01,         // Report Count (1)
        0x75, 0x03,         // Report Size (3)
        0x91, 0x01,         // Output (Constant): padding
        0x95, 0x06,         // Report Count (6)
        0x75, 0x08,         // Report Size (8)
        0x15, 0x00,         // Logical Minimum (0)
        0x26, 0xFF, 0x00,   // Logical Maximum (255): boot-style 0x65 would exclude LANG1 (0x90)
        0x05, 0x07,         // Usage Page (Keyboard/Keypad)
        0x19, 0x00,         // Usage Minimum (0)
        0x2A, 0xFF, 0x00,   // Usage Maximum (255)
        0x81, 0x00,         // Input (Data, Array, Absolute): 6 keys
        0xC0,               // End Collection
        // Mouse
        0x05, 0x01,         // Usage Page (Generic Desktop)
        0x09, 0x02,         // Usage (Mouse)
        0xA1, 0x01,         // Collection (Application)
        0x85, 0x02,         // Report ID
        0x09, 0x01,         // Usage (Pointer)
        0xA1, 0x00,         // Collection (Physical)
        0x05, 0x09,         // Usage Page (Button)
        0x19, 0x01,         // Usage Minimum (1)
        0x29, 0x05,         // Usage Maximum (5)
        0x15, 0x00,         // Logical Minimum (0)
        0x25, 0x01,         // Logical Maximum (1)
        0x95, 0x05,         // Report Count (5)
        0x75, 0x01,         // Report Size (1)
        0x81, 0x02,         // Input (Data, Variable, Absolute): buttons
        0x95, 0x01,         // Report Count (1)
        0x75, 0x03,         // Report Size (3)
        0x81, 0x01,         // Input (Constant): padding
        0x05, 0x01,         // Usage Page (Generic Desktop)
        0x09, 0x30,         // Usage (X)
        0x09, 0x31,         // Usage (Y)
        0x15, 0x81,         // Logical Minimum (-127)
        0x25, 0x7F,         // Logical Maximum (127)
        0x75, 0x08,         // Report Size (8)
        0x95, 0x02,         // Report Count (2)
        0x81, 0x06,         // Input (Data, Variable, Relative)
        0x09, 0x38,         // Usage (Wheel)
        0x15, 0x81,         // Logical Minimum (-127)
        0x25, 0x7F,         // Logical Maximum (127)
        0x75, 0x08,         // Report Size (8)
        0x95, 0x01,         // Report Count (1)
        0x81, 0x06,         // Input (Data, Variable, Relative)
        0x05, 0x0C,         // Usage Page (Consumer)
        0x0A, 0x38, 0x02,   // Usage (AC Pan): horizontal scroll
        0x15, 0x81,         // Logical Minimum (-127)
        0x25, 0x7F,         // Logical Maximum (127)
        0x75, 0x08,         // Report Size (8)
        0x95, 0x01,         // Report Count (1)
        0x81, 0x06,         // Input (Data, Variable, Relative)
        0xC0,               // End Collection
        0xC0,               // End Collection
        // Touch screen
        0x05, 0x0D,         // Usage Page (Digitizers)
        0x09, 0x04,         // Usage (Touch Screen)
        0xA1, 0x01,         // Collection (Application)
        0x85, 0x03,         // Report ID
        0x09, 0x22,         // Usage (Finger)
        0xA1, 0x02,         // Collection (Logical)
        0x09, 0x42,         // Usage (Tip Switch)
        0x09, 0x32,         // Usage (In Range)
        0x15, 0x00,         // Logical Minimum (0)
        0x25, 0x01,         // Logical Maximum (1)
        0x75, 0x01,         // Report Size (1)
        0x95, 0x02,         // Report Count (2)
        0x81, 0x02,         // Input (Data, Variable, Absolute)
        0x95, 0x06,         // Report Count (6)
        0x81, 0x03,         // Input (Constant): padding
        0x05, 0x01,         // Usage Page (Generic Desktop)
        0x09, 0x30,         // Usage (X)
        0x09, 0x31,         // Usage (Y)
        0x15, 0x00,         // Logical Minimum (0)
        0x26, 0xFF, 0x7F,   // Logical Maximum (32767)
        0x75, 0x10,         // Report Size (16)
        0x95, 0x02,         // Report Count (2)
        0x81, 0x02,         // Input (Data, Variable, Absolute)
        0xC0,               // End Collection
        0xC0,               // End Collection
    ]
}
