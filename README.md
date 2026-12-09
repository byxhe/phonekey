> **PhoneKey (Tokdak)** — turns a spare phone into a real Bluetooth keyboard, trackpad and air mouse with full Korean (Hangul) typing. The phone acts as a standard Bluetooth HID device, so nothing is installed on the receiving computer or phone. Android (Kotlin) and iOS (Swift, BLE HID over GATT) apps share one tested core. Notes below are in Korean.

# 톡닥 (Tokdak)

코드와 저장소 이름은 PhoneKey입니다.

남는 스마트폰을 진짜 **한글 블루투스 키보드·트랙패드·마우스**로. 수신 기기(Galaxy, Windows, Mac)에는
앱을 설치하지 않습니다.

원리: 송신폰은 일반 블루투스 HID 키보드 + 마우스로 보이고, 톡닥의 화면 키보드는 실물 키보드처럼
키를 보냅니다. 한글 조합은 실물 블루투스 키보드를 연결했을 때처럼 수신 기기의 한국어 IME가 합니다.

## 화면

- **세로**: 위는 트랙패드(탭 클릭, 두 손가락 탭 우클릭, 두 손가락 스크롤, 길게 눌러 드래그), 아래는
  Esc·Tab·Ctrl·Alt·Win·Ins·Del·Home·End·PgUp·PgDn·방향키·F1–F12 줄과 Gboard 배열의 키보드(숫자 줄 선택).
- **가로**: 분할 풀키보드 / 분할 폰키보드 / 풀키보드 / 폰키보드. 카메라 쪽 가장자리에 설정(연결 표시),
  키보드 전환, Fn(PC 키보드 오른쪽처럼 F키·편집 키·숫자패드), 🖱 스위치(누르는 동안 키보드 전체가 트랙패드,
  위로 밀어 고정). 세 손가락으로 옆으로 쓸면 트랙패드가 오른쪽 → 가운데 → 없음.
- **마우스**: 폰을 쥐고 손목을 돌려 움직이는 에어 마우스(자이로). 위쪽 좌클릭·스크롤 휠·우클릭, 아래 손바닥 받침.
- **공통**: 스페이스바를 누른 채 밀면 커서 이동. 조합키는 누른 채 다른 키, 또는 한 번 탭하면 다음 키에 적용.
  Windows·Android / Mac 배열. 스킨 4종(기본, 다크, 기계식, 게이밍 RGB), 키 소리, 햅틱.

## 구조

```
spec/                     Android·iOS 공용 테스트 데이터: 한글 → 키 벡터, HID report descriptor
docs/feasibility.md       기술 타당성 분석
android/core              순수 Kotlin: 한글 변환, 수신기 IME 모델, 동기화, 키 배열, 조합키, 트랙패드 제스처, HID report
android/app               Android 앱: 블루투스 HID, 입력 캡처, 트랙패드/키 뷰, 스킨, 화면
ios/PhoneKeyKit           Swift 패키지: android/core와 같은 로직 + 블루투스 LE HID(HOGP) 주변기기
ios/PhoneKey              iPhone 앱(SwiftUI + UIKit)
ios/project.yml           XcodeGen 프로젝트 정의
```

핵심 알고리즘은 `android/core/src/main/kotlin/com/phonekey/core/SyncPlanner.kt`의 설명을 보세요.

## 빌드

Android Studio로 `android/` 폴더를 열고 Run. 또는:

```
cd android
./gradlew :core:test            # 한글 변환·동기화 단위 테스트 (기기 불필요)
./gradlew :app:assembleDebug    # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:connectedDebugAndroidTest   # 입력 캡처 테스트 (에뮬레이터/기기)
```

요구 사항: Android 9(API 28) 이상. 인터넷 권한 없음.

### iPhone

Xcode와 XcodeGen이 필요합니다.

```
brew install xcodegen
cd ios && xcodegen && open PhoneKey.xcodeproj
```

Xcode에서 Signing & Capabilities의 Team을 지정하고 iPhone에서 실행하세요. 공용 로직 테스트는 `cd ios/PhoneKeyKit && swift test`.

iOS에는 공개된 HID 기기 API가 없어서, CoreBluetooth로 HID over GATT를 직접 구성하고 서비스 UUID를
128-bit 형식으로 등록하는 비공식 방법을 씁니다(자세한 내용은 `docs/feasibility.md`). 블루투스 LE HID라서
Android·Windows·Mac에는 연결되지만, 블루투스 LE HID를 지원하지 않는 기기에는 연결되지 않습니다.

## 실기기 테스트 순서

1. 송신폰에 앱 설치 → **키보드 모드 시작** → 권한 허용
2. **2분간 검색 허용** → 수신 Galaxy의 설정 > 연결 > 블루투스에서 이 폰을 찾아 페어링
3. 수신 Galaxy에서 삼성 노트 등 입력창을 열어 둠
4. 송신 앱에서 **a** 버튼 → 수신기에 `a`가 입력되면 MVP-01 성공
5. 수신기 입력 언어를 한글로 맞추고 앱의 **한글** 칩 선택 → **한글** 버튼 → `한글`
6. 입력창을 눌러 송신폰 키보드로 `안녕하세요` 타이핑 → 수신기에 실시간 입력
7. Backspace, 영어 섞어 쓰기(`Galaxy 갤럭시`), Enter 확인

수신기의 한/영 상태가 앱과 어긋나면 **수신기만 한/영 전환**을 누르세요.
다른 블루투스 키보드 앱(BLEK, Cordless 등)이 켜져 있으면 등록이 거부되니 먼저 종료하세요.
