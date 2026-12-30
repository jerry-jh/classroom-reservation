#!/usr/bin/env bash
# 백업을 확인하거나 되돌린다.
#   scripts/restore.sh --check 백업파일   임시 DB에 넣어 보고 지운다. 실제 데이터는 바뀌지 않는다.
#   scripts/restore.sh 백업파일           실제 DB를 백업 시점으로 되돌린다. (앱이 잠깐 꺼진다)
set -euo pipefail
export COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.prod.yml}"

check_only=false
if [ "${1:-}" = "--check" ]; then check_only=true; shift; fi
file="${1:-}"
if [ ! -f "$file" ]; then echo "사용법: scripts/restore.sh [--check] 백업파일" >&2; exit 2; fi
file="$(cd "$(dirname "$file")" && pwd)/$(basename "$file")"
cd "$(dirname "$0")/.."

sql() { docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot -N "$@"' sh "$@"; }
load() { gzip -dc "$file" | sql "$1"; }

# 다른 DB를 고르는 명령이 든 덤프는 임시 DB가 아니라 실제 DB를 덮어쓸 수 있어 거부한다.
gzip -t "$file"
if gzip -dc "$file" | grep -cE '^(USE|CREATE DATABASE|DROP DATABASE) ' > /dev/null; then
  echo "scripts/backup.sh로 만든 백업이 아닙니다. (--databases로 뜬 덤프)" >&2; exit 1
fi

echo "1) 임시 DB에 넣어 확인합니다."
tmp="restore_check_$$"
trap 'sql -e "DROP DATABASE IF EXISTS $tmp" < /dev/null' EXIT
sql -e "CREATE DATABASE $tmp" < /dev/null
load "$tmp"
for table in users admins facilities rooms reservations reservation_companions posts; do
  echo "   $table: $(sql "$tmp" -e "SELECT COUNT(*) FROM $table" < /dev/null)건"
done
sql -e "DROP DATABASE $tmp" < /dev/null
trap - EXIT
echo "   백업을 정상으로 읽었습니다."
if $check_only; then exit 0; fi

read -r -p "2) 실제 DB를 이 백업으로 바꿉니다. 이후의 예약은 사라집니다. 계속하려면 yes: " answer
if [ "$answer" != "yes" ]; then echo "취소했습니다. 바뀐 것은 없습니다."; exit 1; fi

trap 'echo "실패했습니다. 앱이 꺼져 있을 수 있습니다. 지금까지의 데이터는 방금 만든 before-restore 백업에 있습니다." >&2' ERR
docker compose stop app
echo "3) 되돌리기 직전 상태를 따로 백업합니다."
BACKUP_DIR=backups/before-restore KEEP_DAYS=30 bash scripts/backup.sh
echo "4) 되돌립니다."
sql -e "DROP DATABASE comindata; CREATE DATABASE comindata CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci" < /dev/null
load comindata
docker compose up -d --no-build --wait app
echo "완료했습니다."
