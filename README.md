# Postura Backend

웹캠 기반 실시간 자세 교정 서비스 **Postura**의 API 서버입니다.
AI 서버가 판별한 자세 데이터를 받아 실시간 피드백, 일별 통계, 맞춤 스트레칭 추천으로 제공합니다.

> 서비스 소개, 화면, 전체 시스템 구성도, ERD는 [조직 README](https://github.com/TABA-postura)에 있습니다.
>
> 관련 저장소: [Frontend](https://github.com/TABA-postura/Frontend) · [AI](https://github.com/TABA-postura/AI)

## 기술 스택

| 구분 | 기술 |
| :--- | :--- |
| 언어 / 프레임워크 | Java 17, Spring Boot 3.5 |
| 데이터 | Spring Data JPA, MySQL, Redis |
| 인증 | Spring Security, JWT, OAuth2 (Google, Kakao) |
| 인프라 | AWS (EC2, ALB, RDS, ElastiCache), Docker, GitHub Actions |

## 데이터 처리 흐름

```mermaid
flowchart LR
    AI[AI 서버<br/>FastAPI] -->|자세 로그| API[로그 수신 API]
    API -.->|202 즉시 응답| AI
    API -->|비동기 처리| SVC[로그 처리]
    SVC -->|최신 상태, 누적 횟수| REDIS[(Redis)]
    SVC -->|경고 자세만| MYSQL[(MySQL)]
    REDIS -->|실시간 피드백 조회| FE[Frontend<br/>React]
    REDIS -->|세션 종료 시 최종 횟수| MYSQL
    MYSQL -->|일별 집계| STAT[일별 통계]
    STAT -->|주간 리포트, 추천| FE
```

## 핵심 설계

### 1. 로그 수신과 저장 분리

자세 로그는 모니터링하는 동안 계속 들어오므로, 저장이 끝날 때까지 AI 서버를 기다리게 하지 않습니다.
요청 형식만 검증해 `202 Accepted`로 응답하고, 저장과 캐시 갱신은 `@Async`로 처리합니다.

### 2. 경고 자세만 MySQL에 저장

모든 로그를 저장하면 바른 자세를 유지하는 동안에도 같은 데이터가 쌓입니다.
그래서 경고 자세가 하나라도 포함된 로그만 MySQL에 남기고, 바른 자세 유지율 계산에 필요한 전체 횟수와 바른 자세 횟수는 Redis에 누적합니다.

### 3. 실시간 피드백은 Redis에서 조회

프론트엔드는 피드백을 짧은 주기로 반복 조회합니다.
사용자별 Redis Hash 하나에 최신 자세와 누적 횟수를 모아 두어, 조회할 때 MySQL을 거치지 않습니다.

### 4. 세션 종료 시 통계 확정

세션을 종료하면 Redis의 누적 횟수를 MySQL에 옮기고 그날의 통계를 바로 다시 계산합니다.
매일 새벽 3시에는 전날 통계를 다시 집계합니다. 리포트는 원본 로그 대신 이 일별 통계를 조회합니다.

### 5. 로그인 방식이 달라도 같은 토큰 사용

이메일 로그인과 소셜 로그인 모두 같은 JWT를 발급합니다.
Refresh Token은 사용자당 하나만 MySQL에 저장하고, 재발급할 때마다 새 값으로 교체합니다.

## API

| 기능 | Method | 경로 | 인증 |
| :--- | :---: | :--- | :---: |
| 회원가입 | POST | `/api/auth/signup` | |
| 로그인 | POST | `/api/auth/login` | |
| 토큰 재발급 | POST | `/api/auth/reissue` | Refresh Token |
| 로그아웃 | POST | `/api/auth/logout` | JWT |
| 소셜 로그인 | GET | `/oauth2/authorization/{google\|kakao}` | |
| 세션 시작 | POST | `/api/monitor/start` | JWT |
| 세션 일시정지 | POST | `/api/monitor/pause` | JWT |
| 세션 재개 | POST | `/api/monitor/resume` | JWT |
| 세션 종료 | POST | `/api/monitor/complete` | JWT |
| 실시간 피드백 조회 | GET | `/api/monitor/feedback` | JWT |
| 주간 리포트 조회 | GET | `/api/report/weekly?weekStart=YYYY-MM-DD` | JWT |
| 콘텐츠 검색 | POST | `/api/content/search` | |
| 콘텐츠 상세 조회 | GET | `/api/content/{id}` | |
| 자세 로그 수신 (AI 서버용) | POST | `/api/ai/log` | |
| 상태 확인 | GET | `/health` | |

## 실행 방법

JDK 17이 필요하며, MySQL(3307)과 Redis(6379)가 먼저 실행되어 있어야 합니다.
`docker-compose.yml`과 프론트엔드·AI 서버까지 함께 실행하는 방법은 [조직 README](https://github.com/TABA-postura)의 "로컬 실행 방법"을 참고하세요.

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

`local` 프로파일을 빼면 운영용 기본 설정이 적용되므로 반드시 지정해야 합니다. 소셜 로그인은 별도의 클라이언트 키가 있어야 동작합니다.

<details>
<summary>운영 환경 변수</summary>

| 변수 | 설명 |
| :--- | :--- |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | MySQL 접속 정보 |
| `SPRING_REDIS_HOST` / `SPRING_REDIS_PORT` | Redis 접속 정보 |
| `JWT_SECRET` | JWT 서명 키 |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | Google 로그인 |
| `KAKAO_CLIENT_ID` / `KAKAO_CLIENT_SECRET` | Kakao 로그인 |

</details>

## 배포

> 현재는 서비스 운영을 종료했습니다. 아래는 운영 당시의 구성입니다.

`main` 브랜치에 push하면 GitHub Actions가 Docker 이미지를 빌드해 Docker Hub에 올리고, EC2에서 새 이미지로 컨테이너를 교체했습니다.
지금은 자동 배포를 끄고 수동 실행만 남겨 두었습니다.

## 프로젝트 구조

```text
src/main/java/com/postura/
├── ai/        # 자세 로그 수신과 저장
├── monitor/   # 모니터링 세션, 실시간 피드백
├── report/    # 일별 통계 집계, 주간 리포트
├── content/   # 자세·스트레칭 콘텐츠
├── auth/      # 로그인, JWT, OAuth2
├── user/      # 사용자 정보
├── health/    # 상태 확인
├── dto/       # 요청·응답 객체
├── config/    # 보안, CORS 등 설정
└── common/    # 예외 처리, 공통 엔티티
```

## 백엔드 담당

| 이름 | 담당 |
| :--- | :--- |
| [강동규](https://github.com/donggyu-kang) | 회원가입·로그인, JWT·OAuth2 인증, 콘텐츠 API, 초기 배포 워크플로 |
| [문형주](https://github.com/moon4528) | 자세 로그 처리, 모니터링 세션, 실시간 피드백, 통계·리포트, 콘텐츠 API, Docker·배포 자동화 |
