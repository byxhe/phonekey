# 기술 타당성 분석 (Phase 0)

작성: 2026-09-28

## 결론

| 플랫폼 | 판정 | 근거 |
|---|---|---|
| Android | **조건부 가능** | 공개 API `BluetoothHidDevice` (API 28+, Classic BR/EDR HID). |
| iOS | **조건부 가능** | 공개 HID 역할은 없음. CoreBluetooth로 HOGP를 직접 구성하되, HID 서비스를 128-bit UUID로 등록하는 **비공식 우회**가 필요. |

확인된 전제: 수신 Galaxy에 실물 블루투스 키보드를 연결하면 한/영 키로 한글로 전환되고 `ㅎ → 하 → 한`이
PC와 똑같이 조합된다(사용자 확인). 즉 두벌식 키만 정확히 보내면 한글 조합은 수신기가 해준다.

## Android에서 확인한 제약 (AOSP `HidDeviceService`)

- **한 번에 한 앱만 등록**: 다른 앱이 등록돼 있으면 `registerApp()`이 `false`
  (`"failed because another app is registered"`). BLEK의 "Error 9"도 이 경우로 보임.
  → 앱은 이 상태를 감지해 안내하고, 사용하지 않을 때는 즉시 `unregisterApp()`.
- **백그라운드로 가면 강제 해제**: UID importance가 `FOREGROUND_IMPORTANCE_CUTOFF`를 넘으면
  `unregisterAppUid()`. → Foreground Service(`connectedDevice`) 필수.
- `sendReport()`는 현재 연결된 호스트에만 보낼 수 있음.
- 권한: Android 12+ `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE`(검색 허용), 14+ `FOREGROUND_SERVICE_CONNECTED_DEVICE`.
- OEM이 HID Device 프로파일을 끌 수 있음 → `getProfileProxy` 실패 시 "미지원" 표시.

## iOS에서 확인한 것

- `CBPeripheralManager`에 HID 서비스 `1812`(16-bit)를 추가하면
  `CBErrorDomain Code=8 "The specified UUID is not allowed for this operation"`.
- `00001812-0000-1000-8000-00805F9B34FB`(128-bit)로 추가하면 통과하고, Android 호스트에서 타이핑됨이 보고됨.
- App Store의 **BT Remote**(iOS 15+, AGPL 오픈소스 `jqssun/darwin-bt-remote`)가 이 방식:
  HOGP GATT 트리를 수동 구성, SIG UUID는 128-bit 표기, 암호화·본딩 필수, 본딩이 꼬이면 재페어링 필요.
- Classic HID는 공개 API가 없어 불가 → BLE HOGP를 지원하는 호스트만 가능(Android, Windows 10+ 등).
- MFi 불필요(하드웨어 액세서리용 제도).
- 리스크: 문서화된 허용이 아니라 검사의 빈틈이라 향후 iOS에서 막힐 수 있음.
- 미확인: iOS 한국어 키보드가 `markedText`를 쓰는지. 동기화 알고리즘은 전체 텍스트 상태만 쓰므로 어느 쪽이든 동작하도록 설계.
- AGPL 코드는 복사하지 않고 GATT 구성 노트만 참고.

## 핵심 설계 결정

1. **송신 IME에서 키를 잡으려 하지 않는다.** IME는 키 이벤트가 아니라 텍스트 상태(`ㅎ`, `하`, `한`)만 준다.
   두벌식 조합은 결정적이므로 텍스트 → 키 테이프(`g`, `gk`, `gks`)로 역산하고, 테이프 단위로 비교한다.
   타이핑은 항상 테이프를 뒤로 늘리므로(도깨비불 `한`→`하나`도 `gks`→`gksk`) 새 키만 보낸다.
2. **수신기 IME 모델**(`ReceiverSimulator`): Windows/삼성키보드식 조합과 자모 단위 Backspace를 흉내 낸다.
   삭제·교정 시 모델을 Backspace하며 새 테이프의 접두 상태와 맞을 때까지 되돌린 뒤 나머지를 입력한다.
3. **조합 끊기**: 송신에서 확정된 `안` 뒤에 `ㅈ`을 치면 수신기는 `앉`으로 합친다. 이때 한/영을 두 번 보내
   아무것도 입력하지 않고 조합만 확정한다.
4. **한/영**: 한국 키보드의 한/영 키(HID LANG1, 0x90). 앱이 수신기 모드를 모델링해 문자권이 바뀔 때 자동 전송.
   피드백 채널이 없으므로 어긋나면 사용자가 "수신기만 한/영 전환"으로 맞춘다.
   (HID LED로 수신기 한/영 상태를 읽는 방법은 없음 — 추진하지 않음.)
5. **Shift**: 소프트 키보드의 Shift 누름은 관찰 불가. 문자에서 도출(`ㄲ` → Shift+R, `A` → Shift+a).
6. **Descriptor**: 키보드(ID 1) + 마우스(ID 2) 복합. 키 배열의 Usage 최대값을 0xFF로 둬서 LANG1(0x90)을 포함
   (부트 키보드 예제의 0x65는 LANG1을 빼먹음). 마우스를 지금 선언해 두어 나중에 재페어링이 필요 없게 함.
7. **개인정보**: INTERNET 권한 없음, 분석·광고 SDK 없음, 입력 문자열 저장 없음(버퍼는 Enter마다 비움).

## 남은 리스크 (실기기에서 확인)

1. 삼성키보드/Gboard가 커스텀 InputConnection에서 한글을 어떤 호출 순서로 보내는지.
2. 수신 삼성키보드의 조합 중 Backspace가 자모 단위인지(모델은 자모 단위 가정).
3. 한/영 두 번으로 조합이 확정되는지(조합 끊기).
4. 숫자·기호가 한글 모드에서 그대로 입력되는지(모델은 그렇다고 가정).
5. 전송 간격(현재 report당 8ms)에서 키 누락이 없는지.
6. 삼성 절전(잠자는 앱)과 재연결 동작.

## 출처

- [AOSP HidDeviceService.java](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/android/app/src/com/android/bluetooth/hid/HidDeviceService.java)
- [conath gist: iOS HID 차단과 128-bit UUID 우회](https://gist.github.com/conath/c606d95d58bbcb50e9715864eeeecf07)
- [jqssun/darwin-bt-remote](https://github.com/jqssun/darwin-bt-remote)
- [BT Remote (App Store)](https://apps.apple.com/at/app/bt-remote-keyboard-trackpad/id6778921831)
- [Apple Developer Forums: iOS as HID device](https://developer.apple.com/forums/thread/725238)
