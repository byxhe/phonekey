[English](README.md) | **한국어**

# PhoneKey (Tokdak / 톡닥)

남는 스마트폰을 **한글 입력이 되는 진짜 블루투스 키보드**로 바꿔 줍니다. 받는 쪽 앱도, 동글도, 드라이버도 필요 없습니다.

## 왜 PhoneKey인가

"폰을 키보드로 쓰는" 앱은 대부분 입력받을 컴퓨터에 짝이 되는 앱이나 서버를 띄워야 합니다. PhoneKey는 그럴 필요가 없습니다. 폰이 실물 블루투스 키보드와 똑같이 **표준 블루투스 HID 키보드**로 페어링되기 때문입니다. 그래서:

- **받는 기기에 아무것도 설치하지 않습니다.** 받는 기기의 블루투스 설정에서 한 번만 페어링하면 바로 입력할 수 있습니다. 갤럭시 폰과 태블릿, Windows PC, Mac 모두 평범한 키보드로 인식합니다.
- **블루투스 키보드를 받는 기기라면 어디서나 됩니다.** 소프트웨어를 설치할 수 없거나 설치하고 싶지 않은 기기에서도 됩니다(아이폰 버전은 Bluetooth LE HID를 씁니다. 아래 설명 참고).
- **한글 조합은 받는 기기의 한국어 입력기가 합니다.** 하드웨어 키보드와 똑같은 방식이라 한글 입력이 자연스럽게 동작합니다. PhoneKey는 글자가 아니라 키 입력을 보냅니다.
- **인터넷 권한이 없습니다.** 키 입력은 블루투스로 페어링된 기기에 바로 갑니다.

앱 이름은 Tokdak(톡닥)이고, 코드와 저장소 이름은 PhoneKey입니다.

> **마우스 기능은 실험 단계입니다.** 트랙패드와 자이로스코프 에어 마우스도 같은 블루투스 HID 연결로 동작하지만, 아직 다듬는 중이라 거칠게 느껴지거나 받는 기기마다 다르게 움직일 수 있습니다. 주력이자 안정된 기능은 키보드입니다.

## 화면

- **세로 화면**: 위쪽에 실험 단계의 트랙패드(탭으로 클릭, 두 손가락 탭으로 오른쪽 클릭, 두 손가락 스크롤, 길게 눌러 끌기)가 있고, 그 아래에 Esc, Tab, Ctrl, Alt, Win, Ins, Del, Home, End, PgUp, PgDn, 방향키, F1–F12 키 줄과 Gboard 배열 키보드(숫자 줄 선택 가능)가 있습니다.
- **가로 화면**: 분리형 풀 키보드, 분리형 폰 키보드, 풀 키보드, 폰 키보드 중에서 고릅니다. 카메라 쪽 가장자리에는 설정(연결 상태 표시), 키보드 전환, Fn(PC 키보드 오른쪽처럼 F키, 편집 키, 숫자 키패드), 🖱 스위치(실험 단계: 누르고 있는 동안 키보드 전체가 트랙패드가 됨, 위로 밀면 고정)가 있습니다. 세 손가락으로 옆으로 밀면 트랙패드가 오른쪽 → 가운데 → 끔 순으로 바뀝니다.
- **마우스 (실험 단계)**: 자이로스코프로 움직이는 에어 마우스입니다. 폰을 쥐고 손목을 돌리면 됩니다. 위쪽에 왼쪽 클릭, 스크롤 휠, 오른쪽 클릭이 있고, 아래쪽은 손바닥 받침입니다.
- **공통**: 스페이스바를 누른 채 밀면 커서가 움직입니다. 보조 키는 다른 키와 함께 누르고 있어도 되고, 한 번 눌러 다음 키에 적용해도 됩니다. Windows/Android 배열과 Mac 배열, 스킨 네 가지(기본, 다크, 기계식, 게이밍 RGB), 키 소리와 진동을 지원합니다.

## 구성

```
spec/                     test data shared by Android and iOS: Hangul → key vectors, HID report descriptor
docs/feasibility.md       technical feasibility analysis
android/core              pure Kotlin: Hangul conversion, receiver IME model, sync, key layouts, modifiers, trackpad gestures, HID reports
android/app               Android app: Bluetooth HID, input capture, trackpad and key views, skins, screens
ios/PhoneKeyKit           Swift package: the same logic as android/core plus a Bluetooth LE HID (HOGP) peripheral
ios/PhoneKey              iPhone app (SwiftUI + UIKit)
ios/project.yml           XcodeGen project definition
```

핵심 알고리즘은 `android/core/src/main/kotlin/com/phonekey/core/SyncPlanner.kt`에 설명되어 있습니다.

## 빌드

### Android

Android Studio에서 `android/` 폴더를 열고 Run을 누르거나, 다음을 실행합니다.

```
cd android
./gradlew :core:test            # Hangul conversion and sync unit tests (no device needed)
./gradlew :app:assembleDebug    # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:connectedDebugAndroidTest   # input capture tests (emulator or device)
```

Android 9(API 28) 이상이 필요합니다. 앱에 인터넷 권한은 없습니다.

### iPhone

Xcode와 XcodeGen이 필요합니다.

```
brew install xcodegen
cd ios && xcodegen && open PhoneKey.xcodeproj
```

Xcode의 Signing & Capabilities에서 Team을 지정하고 아이폰에서 실행합니다. 공통 로직 테스트: `cd ios/PhoneKeyKit && swift test`.

iOS에는 HID 기기 역할을 하는 공개 API가 없어서, 앱이 CoreBluetooth로 HID over GATT를 직접 구성하고 서비스 UUID를 128비트 형식으로 등록합니다. 비공식적인 방법입니다(자세한 내용은 `docs/feasibility.md`). Bluetooth LE HID라서 Android, Windows, Mac에는 연결되지만, Bluetooth LE HID를 지원하지 않는 기기에는 연결되지 않습니다.

## 실기기 테스트

1. 보내는 폰에 앱을 설치 → **키보드 모드 시작** → 권한 허용.
2. **2분간 검색 허용** → 받는 갤럭시에서 설정 > 연결 > 블루투스를 열어 이 폰을 찾아 페어링.
3. 받는 갤럭시에서 입력란을 엽니다(예: Samsung Notes).
4. 보내는 앱에서 **a** 버튼을 누름 → 받는 쪽에 `a`가 나오면 첫 단계 성공.
5. 받는 기기의 입력 언어를 한국어로 맞추고, 앱의 **한글** 칩을 고른 뒤 **한글** 버튼을 누름 → `한글`이 나옵니다.
6. 입력란을 누르고 보내는 폰의 키보드로 `안녕하세요`를 입력 → 치는 대로 받는 쪽에 나타납니다.
7. 백스페이스, 한영 혼용(`Galaxy 갤럭시`), 엔터를 확인합니다.

받는 기기의 한/영 상태가 앱과 어긋나면 **받는 기기만 한/영 전환**을 쓰세요.
다른 블루투스 키보드 앱(BLEK, Cordless 등)이 실행 중이면 등록이 거부되니 먼저 종료하세요.
