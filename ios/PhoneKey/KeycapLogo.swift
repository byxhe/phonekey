import SwiftUI

/// The app name spelled on keycaps, like a keycap keychain: one character per cap on a clear acrylic base.
/// Mirrors KeycapLogo.kt.
struct KeycapLogo: View {
    var text = Bundle.main.object(forInfoDictionaryKey: "CFBundleDisplayName") as? String ?? "PhoneKey"
    var capSize: CGFloat = 44

    var body: some View {
        HStack(spacing: capSize * 0.1) {
            ForEach(Array(text.enumerated()), id: \.offset) { _, c in Keycap(label: String(c), size: capSize) }
        }
        .padding(capSize * 0.12)
        .background(RoundedRectangle(cornerRadius: capSize * 0.32).fill(Color(red: 0.65, green: 0.72, blue: 0.84).opacity(0.2)))
        .overlay(RoundedRectangle(cornerRadius: capSize * 0.32).stroke(Color(red: 0.65, green: 0.72, blue: 0.84).opacity(0.4)))
    }
}

private struct Keycap: View {
    let label: String
    let size: CGFloat

    var body: some View {
        let inset = size * 0.1
        ZStack(alignment: .top) {
            // The skirt, then the top face sitting a little up and in from it.
            RoundedRectangle(cornerRadius: size * 0.2).fill(Color(red: 0.80, green: 0.82, blue: 0.86))
            RoundedRectangle(cornerRadius: size * 0.16)
                .fill(LinearGradient(colors: [.white, Color(red: 0.93, green: 0.945, blue: 0.96)], startPoint: .top, endPoint: .bottom))
                .frame(width: size - inset * 2, height: size - inset * 2.3)
                .padding(.top, inset * 0.4)
            Text(label)
                .font(.system(size: size * 0.42, weight: .bold))
                .foregroundColor(Color(red: 0.16, green: 0.18, blue: 0.22))
                .frame(width: size, height: size - inset * 1.8)
        }
        .frame(width: size, height: size)
    }
}
