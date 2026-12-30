# 교내 강의실 예약 서비스 — 백엔드

2023 GDSC 인하 Project-Marathon(팀 COMIN, 2023.10~11)에서 만든 교내 강의실 예약 서비스의 백엔드입니다.
학과·부서별로 흩어진 강의실 예약을 한곳에서 조회하고 신청할 수 있게 하는 것이 목표였습니다.

- 원본 저장소: `COMIN-Project/BE_SHARE` (팀 조직). 이 저장소는 원본 커밋 기록을 그대로 옮기되, **DB 접속 정보가 담긴 설정 파일을 모든 커밋에서 제거**한 사본입니다.
- 백엔드 커밋은 전부 본인 작성입니다. 프론트엔드(React)는 팀원 담당입니다.

## 맡은 일

- Spring Boot 프로젝트 세팅과 엔티티 설계: User, Room, Facility, Reservation, Admin, Post
- 예약 API: 생성, 조회(전체·사용자별·강의실별), 취소, 동반자 여러 명 등록
- 예약 상태 자동 갱신 스케줄러: `@Scheduled`로 매분 예약됨 → 사용 중 → 종료 전환 (2026-12에 UPDATE 3개로 개선, [기록](docs/progress.md))
- FE–BE 연동을 위한 CORS 설정
- AWS EC2 배포와 RDS(MySQL) 연결: 프론트 팀원이 로컬이 아닌 실제 서버에 붙어 개발할 수 있도록 구성

## 기술

Java 17 · Spring Boot 3.1 · Spring Data JPA · MySQL · AWS EC2 · RDS

## 실행

Docker만 있으면 됩니다. (앱 + MySQL, 화면은 http://localhost:8081)

```sh
cp .env.example .env   # 비밀번호를 바꿔 주세요
docker compose up -d --build --wait
```

- Prometheus: http://localhost:9090
- Grafana: http://localhost:3001 (아이디 `admin`, 비밀번호는 `.env`의 `GRAFANA_PASSWORD`)

### 부하 테스트

예약 데이터가 많이 생기므로, 평소 환경과 분리된 임시 환경(`-p classroom-load`)에서 돌리고 지웁니다. 결과는 [기록](docs/progress.md)에 있습니다.

```sh
docker compose -p classroom-load --env-file .env --env-file k6/ports.env up -d --build --wait
docker compose -p classroom-load --env-file .env --env-file k6/ports.env run --rm k6
docker compose -p classroom-load --env-file .env --env-file k6/ports.env down -v
```

### Java로 직접 실행할 때

```sh
cp src/main/resources/application.properties.example src/main/resources/application.properties
export DB_URL=jdbc:mysql://localhost:3306/comindata DB_USERNAME=... DB_PASSWORD=...
./gradlew bootRun
```

프론트 주소가 `http://localhost:3000`이 아니면 `CORS_ALLOWED_ORIGINS` 환경변수에 넣습니다. 여러 개면 쉼표로 구분합니다.

당시 사용한 EC2·RDS와 AWS 계정은 삭제했습니다.

서버 1대에 다시 배포하는 방법은 [docs/ncp-deploy.md](docs/ncp-deploy.md)에 있습니다.

첫 관리자는 `ADMIN_EMAIL`, `ADMIN_PASSWORD` 환경변수로 만듭니다. (그 이메일의 회원이 없을 때만)

## 로그인과 권한 (2026-12 추가)

Spring Security 세션 로그인입니다. 가입과 로그인을 뺀 모든 API는 로그인해야 합니다.

| 주소 | 누가 |
|---|---|
| `POST /api/users` (가입), `POST /api/login` | 누구나 |
| `POST /api/logout`, `GET /api/users/me`, 강의실·시설·예약·건의사항 조회, 예약·건의사항 등록 | 로그인한 사람 |
| 예약 삭제, 건의사항 수정·삭제, 회원 정보 조회·수정·탈퇴 | 본인과 관리자 |
| 관리자 API 전체, 회원 목록, 시설·강의실 등록·수정·삭제, 회원 역할 변경 | 관리자 |

로그인하지 않으면 401, 권한이 없으면 403입니다. 로그인은 JSON이 아니라 폼 형식(`userEmail=...&password=...`)입니다.
요청 JSON이 바뀐 점은 [기록](docs/progress.md)의 4단계에 있습니다.

## 중복 예약 방지 (2026-12 추가)

원본에는 같은 강의실·같은 시간대의 중복 예약을 막는 로직이 없었습니다. 이후 AI 도구(Claude)를 활용해 추가했습니다.

- **겹침 검증**: `기존 시작 < 새 종료 AND 기존 종료 > 새 시작`이면 겹침으로 보고 409 Conflict를 반환합니다. 끝나는 시각에 바로 시작하는 예약(10:00~11:00 다음 11:00~12:00)은 허용합니다. 시작이 종료보다 늦거나 같으면 400을 반환합니다.
- **동시 요청 처리**: 예약 트랜잭션은 먼저 강의실 행을 `SELECT ... FOR UPDATE`(비관적 잠금)로 읽습니다. 같은 강의실 요청은 앞 트랜잭션이 끝날 때까지 기다리므로, "겹침 확인"과 "저장" 사이에 다른 요청이 끼어들 수 없습니다. 다른 강의실 예약은 서로 기다리지 않습니다.
- **테스트** (`src/test/.../reservation`, 인메모리 H2, GitHub Actions에서 실행)
  - 부분 겹침·완전 포함·같은 시간은 거부, 연속 예약·다른 강의실은 허용, 잘못된 시간 범위 거부
  - 같은 강의실·같은 시간에 동시 20건 → 1건만 성공(3회 반복)
  - 겹치지 않는 시간대 동시 12건 → 12건 모두 성공
  - 서로 걸치는 시간대 동시 20건 → 저장된 예약끼리 겹치는 쌍 0개

관련 코드: `ReservationServiceImpl.createReservation`, `RoomRepository.findByIdForUpdate`, `ReservationRepository.existsOverlapping`

## 회고와 알려진 한계

수상은 못 했습니다. 실제 강의실 예약은 부서별 행정 절차로 운영되는데 그 데이터와 연결하지 못해, 화면만 바뀐 서비스가 됐습니다. 시스템을 바꾸려면 현장 업무와 데이터 연동을 먼저 봐야 한다는 것을 배웠습니다.

코드에서 지금 보이는 한계와 개선 방향:

| 한계 | 개선 방향 |
|---|---|
| 원본 저장소에 DB 접속 정보가 커밋돼 있었음 | 이 사본에서 기록 전체 제거, 설정은 환경변수로 |
| 예약 외 기능의 테스트 코드 없음 | 서비스 단위 테스트 추가 |
