# V2 구현 인계 메모 (2026-12-20)

브랜치 `character` (V1 `feature-implementation`을 합친 위에 구현). 단위 테스트 100개 통과(실패·건너뜀 0), 디버그 빌드 성공, `versionCode 2` / `versionName 2.0`. 그림 367장 검사 통과(`tools/check_sprites.py`), 문서 링크 깨진 것 0(`tools/check_links.py`), 디버그 APK 안 PNG 419개(그림 367 + 아이콘 등). **에뮬레이터에서는 아직 한 번도 실행하지 않음.**

## 앞으로 사용자가 해야 할 일 (에뮬레이터 확인)
위험이 큰 순서.

1. 첫 실행: 직업과 성별을 고르는 화면이 뜨는지. **V1 데이터가 있는 상태**(기존 캐시·기록)에서 업데이트해도 잔액·기록이 그대로이고 선택 화면이 뜨는지. 300캐시가 처음 고를 때 한 번만 들어오는지(화면 재진입, 직업을 바꿨다가 처음 직업으로 돌아와도 추가 지급 없음).
2. 구매: 잔액이 모자라면 [사기]가 비활성인지, 연타해도 한 번만 출금되는지, 구매 뒤 캐시 장부에 `PURCHASE`가 남는지.
3. 장착·해제: 머리·무기는 비울 수 있고 몸·신발은 기본 복장으로 돌아가는지. 직업·성별을 바꿔도 직업별로 산 아이템과 장착이 유지되는지.
4. 잠금 중: 캐릭터 탭의 구매·장착·직업·성별 변경이 모두 비활성인지(잠금이 시작될 때 상점이 열려 있었어도).
5. 잠금 화면 전투 장면: 7틱(한 틱 0.4초)이 반복되는지, 몬스터 3종이 순서대로 나오는지, 화면을 끄면 멈추고 켜면 이어지는지, 터치를 안 받는지, **짧은 화면·가로 모드에서는 장면이 일부러 빠지며, 확인할 것은 [해제] 버튼에 닿을 수 있는지**(아래 보류 항목 참고).
6. 그림이 겹쳐 맞는지: 전사·도적·법사 × 남·여, 아이템 12개씩 장착해 보며 머리카락·망토가 갑옷 위에 보이는지, 무기가 몸 앞뒤로 어색하지 않은지.
7. 설정 > 그림 출처 보기: 목록이 나오고 스크롤되는지.

## 사용자 결정
- U1: 그림 한 장 = 128×128(계획의 64×64 대신). 캐릭터 64 몸은 128 칸 가운데(여백 32), 192칸 무기는 가운데 128만 사용.
- U2: 직업 3 × 성별 2 = 6 캐릭터. 성별은 처음 직업 고를 때 같이 고르고 캐릭터 탭에서 언제든 무료로 변경. 산 아이템·장착은 성별 공통, 그림만 성별별. 그림 187 → 367장. 아이템 부품은 남·여 몸 둘 다 지원하는 것만.
- U3: LPC 미리보기 파일 내려받기는 묻지 말고 진행, 미리보기를 보여 줄 필요 없음.
- U4: 기본 모습, 아이템 36개의 부품·이름·가격, 몬스터 3종, 배경은 "전부 네가 정해" → 컨트롤러가 정함(결정표는 `tools/lpc_recipe.json`과 `app/src/main/java/app/focuslock/character/ItemCatalog.kt`, 요약은 아래 R7~R10).

## 내가 대신 정한 것 (Rulings)
- R1: 실행 순서 1, 4, 7(조사), 2, 3, 5, 6, 7(나머지), 8 — 아이템 이름·가격이 고른 LPC 부품에서 나와야 해서. 틀리면: 순서만 바뀜, 비용 없음.
- R2: Task 5는 몬스터 이름을 임시로 두었다가 Task 7에서 실제 3종으로 교체. 틀리면: 이름 목록 한 줄.
- R3: Task 6의 그림 출처 화면은 한 줄 자리표시로 두고 Task 7이 덮어씀. 틀리면: 파일 하나(`res/raw/credits.txt`).
- R4: LPC 저장소는 통째로 받지 않고 정의 JSON을 데이터로만 읽고 필요한 PNG만 받음(코드 실행 없음). 오른쪽 행, 대기 = walk 0칸, 공격 = 직업 동작, 라이선스는 CC-BY-SA 3.0으로 표기. 틀리면: 도구 입력만 바꿔 다시 굽기.
- R5: 계획의 `/home/kjh/...` 경로는 `/home/user/focus-lock-app`로 읽고 LPC 원본은 저장소 밖에 둠. 틀리면: 비용 없음.
- R6: 성별 반영 설계 — `CharacterProfile.gender` 컬럼(마이그레이션 1→2에 포함, 미배포라 수정), `Gender` enum, `chooseClass(cls, gender)` 하나로 함께 저장, 그림 이름 `{직업}_{성별}_base_{동작}` / `{아이템ID}_{성별}_{동작}`. 틀리면: 함수 시그니처와 이름 규칙 몇 곳.
- R7: 법사 공격 = thrust(설계는 주문). LPC에서 spellcast 지원 지팡이가 1종뿐이라. 틀리면: 맨손 법사와 맨손 도적의 공격 자세가 같아 보임 → 법사 동작만 `lpc_recipe.json`에서 바꿔 다시 굽기.
- R8: 배경은 외부 소스 대신 `tools/make_bg.py`로 자작(256×128). 틀리면: 배경 PNG 한 장 교체.
- R9: OGA-BY 3.0 전용 부품 10개(기본 티셔츠·반바지, 셔츠 몇 개, 레깅스, revised boots, arming/scimitar/longsword slash 시트) 수용. 설계 §9.4(상업 이용·변경 허용·출처 표기)를 충족하지만 계획 Global Constraints 목록에는 없음. 틀리면: 해당 10개 부품 교체.
- R10: 전사 남자 머리 spiked → buzzcut(투구 밖으로 머리카락이 튀어나와서). 틀리면: 레시피 한 줄.
- 부품 대체: 수정 지팡이 = loop + 파란 수정, 다이아 지팡이 = diamond + 보라 수정, 눈 레이어 생략(머리 시트에 눈 포함).

## 보류한 사소한 지적 (Known limits)
- 아이템끼리는 서로 가리지 않음(바지가 장화 위, 무기 뒷면이 망토 위 일부 프레임). 몬스터 `down`은 정면 누운 그림뿐.
- 화면 높이가 560dp 미만(예: 가로 모드)이면 잠금 화면에서 전투 장면을 숨김. `LockActivity` Column에는 여전히 스크롤이 없어 글자 크기를 아주 키우거나 창이 매우 낮으면 잘릴 수 있음. `ClassPick` 더블탭은 중복 호출(무해).
- `CharacterService` 트랜잭션 안 DB 예외는 `Result.failure`가 아니라 throw → 런처 코루틴이 죽을 수 있음(롤백은 됨). 성별 토글 때 오류 메시지가 안 지워짐.
- 병렬 `buy` 테스트 없음(직렬 연타만 검증), 잠금 테스트에서 equipped/gender 불변 미확인.
- Task 1 사소한 것: 마이그레이션 `IF NOT EXISTS`, 임포트 순서. 스키마 JSON은 디버그 APK에만 들어감(`getByName("debug").assets`).
- 릴리스에 shrinkResources를 켜면 그림이 getIdentifier로만 참조돼 지워질 수 있음 → 그때 res/raw/keep.xml(tools:keep="@drawable/*") 추가.
- `res/raw/credits.txt` 머리말에 CC-BY-SA 조건이 적혀 있음 — 앱을 배포할 때 라이선스 검토 필요(설계 §13).

## 그림 다시 만들기
LPC 원본은 `art/source/spritesheets/`(받은 PNG 225개)에 있다. 파이썬 3 + Pillow 필요. 모두 저장소 루트에서 실행.
1. `python3 -I tools/resolve_lpc.py tools/lpc_recipe.json <LPC정의폴더> <files.txt> art/CREDITS.md app/src/main/res/raw/credits.txt` — 레시피에 층 정보를 채우고 받을 PNG 목록 출력(`<LPC정의폴더>`에는 `sheet_definitions/`, `palette_definitions/`, `CREDITS.csv`, `<files.txt>`는 LPC 저장소의 spritesheets PNG 경로 목록). 목록의 파일은 raw.githubusercontent.com에서 `art/source/`로 받는다.
2. `python3 -I tools/compose_lpc.py tools/lpc_recipe.json art/source app/src/main/res/drawable-nodpi` — 캐릭터·아이템·몬스터 PNG 굽기.
3. `python3 -I tools/make_bg.py app/src/main/res/drawable-nodpi/bg_field.png` — 배경.
4. `python3 -I tools/check_sprites.py app/src/main/res/drawable-nodpi` — 367장이 이름·크기·RGBA 모두 맞는지(`--selftest` 있음).
5. `python3 -I tools/check_links.py .` — 문서 링크 검사(`--selftest` 있음).
