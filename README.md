# 집중 잠금

공부할 때 폰을 스스로 잠그는 안드로이드 앱. 잠금 중에는 전화와 문자만 쓸 수 있고, 비밀번호는 가족 같은 제3자가 정해 본인은 풀 수 없음.
집중한 시간은 기록으로 쌓이고, 모은 캐시로 캐릭터를 꾸밈.

<p>
  <img src="docs/images/lock.png" width="260" alt="스톱워치 아래에서 도적이 몬스터를 쓰러뜨리는 잠금 화면">
  <img src="docs/images/home.png" width="260" alt="오늘 누적 시간과 목표, 캐릭터가 보이는 홈 화면">
</p>

최신 버전: **2.1** (2026-12 기준) · [APK 내려받기](https://github.com/kjh082427/focus-lock-app/releases/latest)

## 기능

- **잠금:** 시간 잠금과 무제한 잠금. 다른 앱을 열면 잠금 화면으로 돌아옴
- **집중 시간:** 스톱워치, 오늘 누적, 하루 목표, 캘린더 기록
- **보상:** 목표를 채우면 캐시 지급. 연속으로 채울수록 늘어남
- **캐릭터:** 전사, 도적, 법사가 잠금 화면에서 걸으며 자동으로 싸움. 아이템 36개
- **이스터에그:** 집중한 시간대별로 다른 메시지를 담음
- **앱 안 업데이트:** 2.1부터 새 버전을 앱에서 바로 설치

## 설치

1. 안드로이드 14 이상 폰에서 [최신 배포](https://github.com/kjh082427/focus-lock-app/releases/latest)의 APK를 내려받아 실행
2. 앱의 안내에 따라 권한 5개를 켬
3. 풀어 줄 사람이 비밀번호 4자리를 정함

2.0 위에 설치하면 기록이 유지됨.

## 버전별 발전 기록

| 버전 | 시기 | 한 줄 요약 |
|---|---|---|
| V1 | 2026-12 | 잠금, 집중 시간, 캘린더, 캐시 |
| V2 (2.0) | 2026-12 | 캐릭터, 자동 전투, 상점 |
| 2.1 | 2026-12 | 새 디자인, 걷는 전투와 이펙트, 앱 안 업데이트 |

분야별로 무엇을 왜 그렇게 만들었는지는 아래 기록에 정리함.

| 기록 | 내용 |
|---|---|
| [요구사항](docs/branches/requirements.md) | 의도와 규칙을 정한 과정 |
| [기능 구현](docs/branches/feature-implementation.md) | 잠금, 집중 시간, 저장, 업데이트 |
| [화면 디자인](docs/branches/app-ui.md) | 화면 구성, 테마, 흐름 |
| [캐릭터와 전투](docs/branches/character.md) | 직업, 전투 연출, 상점, 그림 제작 |

## 핵심 설계 결정

- **접근성 서비스로 차단:** 화면을 덮는 방식보다 감지가 빨라 다른 앱이 보일 틈이 적음
- **상태 변경은 한 곳에서만:** 시간 만료, 비밀번호 해제, 재부팅이 겹쳐도 기록과 보상이 한 번만 저장됨
- **전투는 시간만으로 계산:** 저장할 상태가 없고 모든 장면을 테스트할 수 있음
- **서버 없음:** 기록은 폰에만 저장. 인터넷은 새 버전 확인과 내려받기에만 사용

## 기술 스택

Kotlin, Jetpack Compose, Coroutines, Room, Robolectric. 그림 제작 도구는 Python과 Pillow.

## 직접 빌드

```bash
./gradlew testDebugUnitTest assembleDebug
```

처음 설정 없이 화면만 확인하려면 `assembleDev`로 개발자용 앱을 만듦.

## 한계와 알려진 문제

- 안전 모드로 켜면 잠금을 막지 못함
- 에뮬레이터에서만 확인함. 알림 억제와 화면 켜기는 폰 제조사마다 다를 수 있음

## 다음 계획과 관련 문서

- 실제 폰 확인, 아이템과 몬스터 추가
- [의도 문서](docs/intent/focus-lock-app.md) · [전체 설계](docs/superpowers/specs/2026-12-19-focus-lock-app-design.md) · [저장소 운영 방식](docs/intent/repo-workflow.md)

## 그림 출처

캐릭터, 아이템, 몬스터는 [Universal LPC Spritesheet Character Generator](https://github.com/LiberatedPixelCup/Universal-LPC-Spritesheet-Character-Generator)의 그림을 고쳐 만들었고 CC-BY-SA 3.0 등의 라이선스를 따름. 작가와 라이선스 전체 목록은 [art/CREDITS.md](art/CREDITS.md)에 있음.
