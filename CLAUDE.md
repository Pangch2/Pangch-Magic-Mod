# Pangch Magic Mod

마법을 추가하는 마인크래프트 Fabric 모드. ECS(Entity Component System)와 DOD(Data-Oriented Design) 기반의 최적화된 구조로 개발한다.

## 환경

- Minecraft 26.4.1, Fabric Loader 0.20.1, Fabric API 0.170.0+26.4.1
- Java 25, Gradle 9.9.0, Fabric Loom 1.20.2
- 버전은 `gradle.properties`에서 관리한다
- 모드 ID: `pangch-magic-mod`, 패키지: `pangch.pangchMagicMod`

## 빌드 / 실행

```
./gradlew build        # PowerShell: .\gradlew.bat build (게임 테스트 포함)
./gradlew runClient
./gradlew runClientGameTest   # 실제 클라이언트로 화면 검증, 스크린샷은 build/run/clientGameTest/screenshots
./gradlew runServer
./gradlew runDatagen
```

Gradle 데몬은 `gradle/gradle-daemon-jvm.properties`에 따라 Java 25를 사용하므로 `JAVA_HOME`을 바꿀 필요가 없다. JDK 25 위치는 `gradle.properties`의 `org.gradle.java.installations.paths`로 지정한다.

## 구조

- `src/main`: 공통/서버 코드 (게임 로직)
- `src/client`: 클라이언트 전용 코드 (렌더링, 입력, 데이터 생성)
- `src/gametest`: 서버나 클라이언트를 띄워 검증하는 게임 테스트
- `docs/design.md`: 모드 설계. `[제안]` 표시는 아직 확정되지 않은 내용이다
- 엔트리포인트: `PangchMagicMod`, `PangchMagicModClient`, `PangchMagicModDataGenerator`
- Mixin 패키지: `pangch.pangchMagicMod.mixin`, 클라이언트는 `pangch.pangchMagicMod.mixin.client`

`src/main`에서 클라이언트 전용 클래스를 참조하지 않는다.

## 원본 리소스

루트의 `resources/`는 SVG 같은 원본 리소스를 모아두는 폴더다. 빌드에 포함되지 않으며, 게임에서 쓰는 파일은 변환해서 `src/main/resources/assets/pangch-magic-mod/`에 둔다.

- `resources/MagicArt.java` → 마법진, 화면, 마법서, 스크롤, 제작대, 상태 효과 그림. 고친 뒤 루트에서 `java -Dfile.encoding=UTF-8 resources/MagicArt.java`로 다시 만든다
- `resources/mod-icon.png` → 모드 아이콘 (32×32 원본을 128×128로 nearest-neighbor 확대)

## 설계 원칙 (ECS / DOD)

- **Entity**: 데이터나 로직이 없는 정수 ID. 마인크래프트의 `Entity`와 구분한다.
- **Component**: 로직 없는 순수 데이터. 가능하면 객체 대신 원시 타입 배열(SoA)에 연속으로 저장한다.
- **System**: 필요한 컴포넌트를 가진 엔티티를 일괄 처리하는 로직. 상태를 갖지 않는다.
- 틱/렌더 경로에서는 객체 할당, 박싱, 스트림 사용을 피한다.
- 마인크래프트 객체(월드, 플레이어 등)와의 변환은 ECS 경계에서만 한다.
- 최적화는 측정(프로파일링)으로 확인한다.
