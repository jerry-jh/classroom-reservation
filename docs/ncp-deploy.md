# NCP 서버 1대에 배포하기

서버 1대(vCPU 2, 메모리 4GB, Ubuntu)에 앱, MySQL, 모니터링을 모두 Docker Compose로 올린다.

```
인터넷 ──80·443──▶ Caddy ──▶ 앱 ──▶ MySQL
                              ▲
       SSH 터널 ──▶ Grafana ──▶ Prometheus ◀── node-exporter
                      │
                      └──▶ 디스코드 알람
```

밖으로 열린 것은 Caddy뿐이다. 서버를 만드는 순간부터 요금이 나오니, 시작하기 전에 NCP 요금 계산기로 확인한다.
NCP 화면의 메뉴 이름은 바뀔 수 있다. 이 문서는 실제 NCP 서버에서 해 보기 전에 썼다.

## 1. NCP에서 서버 만들기

1. **VPC와 Public Subnet을 만든다.**
   이유: 서버가 들어갈 네트워크가 있어야 하고, Public이어야 인터넷에서 접속할 수 있다.
2. **ACG(방화벽)를 새로 만들고 아래 규칙을 넣는다.**
   이유: 필요한 문만 연다. MySQL(3306)이나 Grafana(3001)는 넣지 않는다.

   | 방향 | 프로토콜 | 상대 | 포트 | 용도 |
   |---|---|---|---|---|
   | Inbound | TCP | 내 IP/32 | 22 | SSH. 나만 접속 |
   | Inbound | TCP | 0.0.0.0/0 | 80 | 인증서 발급, https로 넘기기 |
   | Inbound | TCP | 0.0.0.0/0 | 443 | 서비스 |
   | Outbound | TCP | 0.0.0.0/0 | 1-65535 | 이미지와 인증서 받기 |
   | Outbound | UDP | 0.0.0.0/0 | 1-65535 | DNS, 시간 맞추기 |

   직접 만든 ACG는 Outbound 규칙이 없으면 나가는 연결도 모두 막힌다. ([NCP ACG 가이드](https://guide-fin.ncloud-docs.com/docs/server-acg-vpc))
3. **서버를 만든다.** Ubuntu 24.04(없으면 22.04), vCPU 2, 메모리 4GB, 위의 ACG 선택. 인증키(.pem)는 잘 보관한다.
   이유: 인증키가 있어야 관리자 비밀번호를 볼 수 있다.
4. **공인 IP를 만들어 서버에 붙인다.**
   이유: 도메인이 가리킬, 바뀌지 않는 주소가 필요하다.
5. **도메인의 A 레코드를 공인 IP로 바꾼다.** 내 컴퓨터에서 `nslookup 도메인`을 해서 공인 IP가 나오면 된다.
   이유: Caddy가 인증서를 받을 때 이 도메인이 정말 이 서버인지 검사받는다. 여러 번 실패하면 한동안 발급이 막히므로 먼저 확인한다.

## 2. 서버 준비

콘솔의 **서버 관리 및 설정 변경 > 관리자 비밀번호 확인**에서 관리자 이름과 비밀번호를 보고 접속한다.

```bash
ssh 관리자이름@공인IP
```

1. **비밀번호를 바꾼다.** 이유: 콘솔에서 본 처음 비밀번호를 계속 쓰지 않는다.

   ```bash
   passwd
   ```

2. **Docker를 설치한다.** 이유: 앱에 필요한 나머지는 모두 컨테이너 안에 있다.

   ```bash
   sudo apt-get update && sudo apt-get install -y docker.io docker-compose-v2 docker-buildx git
   ```

   ```bash
   sudo usermod -aG docker $USER
   ```

   로그아웃했다가 다시 접속한 뒤 `docker compose version`이 나오는지 본다.

3. **스왑 2GB를 만든다.** 이유: 서버에서 앱을 빌드하는 동안 메모리가 모자라 다른 컨테이너가 죽는 것을 막는다.

   ```bash
   sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
   ```

   ```bash
   echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
   ```

## 3. 앱 올리기

1. **코드를 받는다.** 이유: 설정과 스크립트가 모두 저장소에 있다.

   ```bash
   git clone https://github.com/jerry-jh/classroom-reservation.git && cd classroom-reservation
   ```

2. **비밀값을 만든다.** 이유: 비밀번호는 저장소에 넣지 않고 서버에만 둔다.

   ```bash
   cp .env.prod.example .env && chmod 600 .env
   ```

   `openssl rand -hex 24`를 네 번 실행해서 비밀번호 4개를 만들고, `nano .env`로 비밀번호와 `DOMAIN`, `ADMIN_EMAIL`, `DISCORD_WEBHOOK_URL`(8번 참고)을 채운다. DB 비밀번호는 처음 켤 때 정해지므로 켜기 전에 채워야 한다.

3. **켠다.** 이유: 빌드부터 정상 확인까지 한 번에 한다. 테이블은 Flyway가 만든다.

   ```bash
   docker compose -f docker-compose.prod.yml up -d --build --wait
   ```

## 4. 확인

1. **브라우저로 `https://도메인`에 들어간다.** 가입 → 로그인 → 예약 → 취소를 해 본다.
   이유: 인증서, 쿠키, DB가 모두 맞아야 예약까지 된다.
   안 열리면 `docker compose -f docker-compose.prod.yml logs caddy`를 본다. 대부분 도메인이나 ACG 문제다.
2. **내 컴퓨터에서 외부 노출을 확인한다.** 첫 번째는 404, 나머지는 연결 실패가 나와야 한다.
   이유: 설정 파일만 보지 말고 밖에서 직접 확인해야 한다.

   ```powershell
   curl.exe -s -o NUL -w "%{http_code}" https://도메인/actuator/health
   ```

   ```powershell
   8080, 9091, 9090, 3001, 3306 | ForEach-Object { Test-NetConnection 도메인 -Port $_ | Select-Object RemotePort, TcpTestSucceeded }
   ```

3. **Grafana는 SSH 터널로 본다.** 이유: 밖에 열지 않고 나만 볼 수 있다.

   ```powershell
   ssh -L 3002:127.0.0.1:3001 관리자이름@공인IP
   ```

   이 창을 켜 둔 채 http://localhost:3002 에 `admin`과 `.env`의 `GRAFANA_PASSWORD`로 로그인한다.

4. **재부팅해 본다.** `sudo reboot` 후 몇 분 뒤 사이트가 다시 열리는지 본다.
   이유: 자동 재시작은 실제로 꺼 봐야 믿을 수 있다.

## 5. 백업

1. **백업하고, 되살려지는지 확인한다.** 이유: 되살려 보지 않은 백업은 믿을 수 없다. `--check`는 임시 DB에만 넣어 보고 지운다.

   ```bash
   ./scripts/backup.sh
   ```

   ```bash
   ./scripts/restore.sh --check "$(ls -t backups/comindata-*.sql.gz | head -1)"
   ```

2. **매일 새벽 4시에 자동으로 백업한다.** 7일이 지난 백업은 지워진다. 이유: 사람은 잊어버린다.

   ```bash
   (crontab -l 2>/dev/null; echo "0 4 * * * cd $PWD && ./scripts/backup.sh >> backups/backup.log 2>&1") | crontab -
   ```

3. **가끔 내 컴퓨터로도 받아 둔다.** 이유: 서버가 통째로 사라지면 서버 안의 백업도 사라진다. 회원 정보가 들어 있으니 공유하지 않는다.

   ```powershell
   scp "관리자이름@공인IP:classroom-reservation/backups/comindata-*.sql.gz" .
   ```

**되돌릴 때:** `./scripts/restore.sh backups/파일이름` 을 실행하고 `yes`를 입력한다. 되돌리기 직전 상태도 `backups/before-restore/`에 남는다.

## 6. 새 버전 올리기

```bash
./scripts/backup.sh && git pull && docker compose -f docker-compose.prod.yml up -d --build --wait
```

이유: 테이블이 바뀌는 버전일 수 있어서 백업을 먼저 한다. 앱이 바뀌는 동안 1분쯤 접속이 안 되고, 모두 로그아웃된다.

**테이블을 바꾸고 싶으면** 엔티티를 고치고 `src/main/resources/db/migration/V2__설명.sql`을 새로 만든다. 이미 배포한 파일은 고치지 않는다.
이유: Flyway는 실행한 파일의 내용을 기억하고, 달라지면 서버를 켜지 않는다.

## 7. (선택) 로컬 DB의 데이터를 서버로 옮기기

새로 시작할 거면 건너뛴다. **서버의 데이터는 옮긴 데이터로 바뀐다.**

1. 내 컴퓨터의 Git Bash에서 백업한다. 읽기만 하므로 로컬 데이터는 그대로다.

   ```bash
   COMPOSE_FILE=docker-compose.yml ./scripts/backup.sh
   ```

2. 만들어진 파일을 `scp`로 서버의 `classroom-reservation/backups/`에 올린다.
3. 서버에서 되돌리기를 한다. 이유: 로컬 DB에는 Flyway 기록이 없다. `FLYWAY_BASELINE_ON_MIGRATE=true`는 "V1은 이미 되어 있다"고 기록만 하게 한다.

   ```bash
   FLYWAY_BASELINE_ON_MIGRATE=true ./scripts/restore.sh backups/파일이름
   ```

4. 설정을 원래대로 돌린다. 이유: 켜 두면 엉뚱한 DB에 연결돼도 막아 주지 못한다.

   ```bash
   docker compose -f docker-compose.prod.yml up -d --wait
   ```

관리자 비밀번호는 옮겨 온 DB의 것을 쓴다. `.env`의 `ADMIN_PASSWORD`는 그 이메일의 회원이 없을 때만 쓰인다.

## 8. 장애 알람 켜기

이미 배포한 서버에 알람을 추가하는 순서다. **2번(.env)을 3번(코드 받기)보다 먼저 한다.** 새 compose 파일은 `DISCORD_WEBHOOK_URL`이 없으면 실행되지 않고, 매일 하는 백업도 같이 멈추기 때문이다.

1. **디스코드에서 웹훅 주소를 만든다.** 알람 받을 채널의 **설정(톱니바퀴) > 연동 > 웹후크 > 새 웹후크 > 웹후크 URL 복사**.
   이유: 이 주소로 보낸 글이 채널에 올라온다. 주소를 아는 사람은 누구나 글을 쓸 수 있으니 비밀번호처럼 다룬다.
2. **서버의 `.env`에 추가한다.** `nano .env`를 열고 맨 아래에 `DISCORD_WEBHOOK_URL=복사한주소`를 넣는다.
   이유: 명령어로 넣으면 주소가 셸 기록에 남는다.
3. **새 버전을 올린다.** 이유: 6번과 같다. 백업부터 한다.

   ```bash
   cd ~/classroom-reservation && ./scripts/backup.sh && git pull && docker compose -f docker-compose.prod.yml up -d --build --wait
   ```

4. **알람이 오는지 직접 확인한다.** 앱을 끄면 2~3분 뒤 🔴, 다시 켜면 1~2분 뒤 🟢가 와야 한다. 그동안 사이트는 접속이 안 된다.
   이유: 울려 본 적 없는 알람은 믿을 수 없다.

   ```bash
   docker compose -f docker-compose.prod.yml stop app
   ```

   ```bash
   docker compose -f docker-compose.prod.yml start app
   ```

5. **밖에서 보는 감시를 켠다.** GitHub 저장소의 **Settings > Secrets and variables > Actions**에서
   - **Variables** 탭: `SITE_URL` = `https://도메인`
   - **Secrets** 탭: `DISCORD_WEBHOOK_URL` = 웹훅 주소

   그다음 **Actions > uptime > Run workflow**로 한 번 실행하고, 로그에 `1번째 확인: 200`이 나오는지 본다.
   이유: 서버가 통째로 죽으면 서버 안의 Grafana도 알람을 못 보낸다. GitHub이 10분마다 밖에서 확인한다.

**알람 규칙과 기준값의 이유**는 [monitoring/grafana/alerting/rules.yml](../monitoring/grafana/alerting/rules.yml)에 하나씩 적혀 있다. 고칠 때는 이 파일을 고치고 다시 올린다. Grafana 화면에서는 고칠 수 없다.

**알아둘 점**
- 같은 장애가 계속되면 12시간에 한 번만 다시 알린다.
- GitHub 예약 실행은 붐비면 늦어진다. 저장소에 60일 동안 활동이 없으면 꺼지므로 Actions 화면에서 다시 켜야 한다.
- 이번부터 Grafana 비밀번호는 Grafana가 처음 켜질 때 정해지고, 나중에 `.env`를 바꿔도 적용되지 않는다.

## 9. 하루 로그 요약 켜기

매일 아침 최근 24시간의 에러·경고 수, 많이 나온 예외, 1초 넘게 걸린 요청을 디스코드로 보낸다. 8번을 먼저 끝내야 한다.

1. **서버 시간을 한국 시간으로 맞춘다.** 이유: cron은 서버 시간대로 움직인다. 5번의 새벽 4시 백업도 이때부터 한국 시간 4시가 된다.

   ```bash
   sudo timedatectl set-timezone Asia/Seoul && sudo systemctl restart cron
   ```

2. **새 버전을 올린다.** 이유: 느린 요청을 로그에 남기는 코드가 앱에 들어 있다.

   ```bash
   cd ~/classroom-reservation && ./scripts/backup.sh && git pull && docker compose -f docker-compose.prod.yml up -d --build --wait
   ```

3. **보내기 전에 화면으로 먼저 본다.** 이유: 가려져야 할 값이 남아 있지 않은지 직접 확인한다.

   ```bash
   python3 scripts/log_summary.py --dry-run
   ```

4. **한 번 보내 본다.** 디스코드에 📋 메시지가 오면 된다.

   ```bash
   python3 scripts/log_summary.py
   ```

5. **매일 아침 9시에 실행한다.** 이유: 하루를 시작할 때 어제 일을 볼 수 있다.

   ```bash
   (crontab -l 2>/dev/null; echo "0 9 * * * cd $PWD && python3 scripts/log_summary.py >> backups/log-summary.log 2>&1") | crontab -
   ```

6. **(선택) AI 요약을 붙인다.** NCP 콘솔의 **CLOVA Studio > API 키**에서 키를 발급받아 서버의 `.env`에 `CLOVA_API_KEY=키`로 넣는다. 앱을 다시 켤 필요는 없다.
   이유: 집계만으로도 충분하므로 필요할 때만 쓴다. 키가 없거나 호출이 실패하면 집계만 온다.
   쓴 만큼 요금이 나온다. 에러·경고·느린 요청이 하나도 없는 날은 부르지 않는다.

**알아둘 점**
- 새 버전을 올리면 앱 컨테이너가 새로 만들어져 그전 로그가 사라진다. 요약의 괄호 안 시간이 실제로 확인한 범위다.
- 이메일, IP, 토큰, 비밀번호, 전화번호 모양은 가리고 보낸다. 하지만 **사람 이름처럼 모양이 정해지지 않은 값은 가리지 못할 수 있다.** 채널은 나만 볼 수 있게 둔다.
- AI 요약은 틀릴 수 있다. 판단은 집계와 실제 로그로 한다.

## 주의

- `docker compose down -v`는 쓰지 않는다. `-v`가 DB와 인증서를 지운다. 끌 때는 `-v` 없이 `down`만 한다.
- 가입은 누구나 할 수 있다. 아는 사람만 쓰게 하려면 가입 제한이 따로 필요하다.
- 자동 재시작은 프로그램이 종료됐을 때만 동작한다. 켜진 채 응답이 없는 경우는 직접 `restart` 해야 한다.
- 서버가 1대라서 서버가 고장 나면 서비스도 멈춘다. 백업을 다른 곳에 두는 것이 중요하다.
- 안 쓰게 되면 서버, 공인 IP, 디스크를 모두 반납한다. 남겨 두면 요금이 계속 나올 수 있다.
