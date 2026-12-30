#!/usr/bin/env bash
# DB를 backups/comindata-날짜-시각.sql.gz 로 백업한다. 앱을 끄지 않아도 된다.
# 사용법: scripts/backup.sh
#   KEEP_DAYS=7            며칠 지난 백업을 지울지 (기본 7일)
#   BACKUP_DIR=backups     저장할 폴더
#   COMPOSE_FILE=...       다른 compose 파일의 DB를 백업할 때 (기본 docker-compose.prod.yml)
set -euo pipefail
umask 077 # 회원 정보가 들어 있으므로 나만 읽을 수 있게 만든다
cd "$(dirname "$0")/.."
export COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.prod.yml}"
dir="${BACKUP_DIR:-backups}"
keep="${KEEP_DAYS:-7}"

mkdir -p "$dir"
file="$dir/comindata-$(date +%Y%m%d-%H%M%S).sql.gz"
trap 'rm -f "$file.part"' EXIT

# --single-transaction: 예약을 막지 않고 한 시점의 데이터를 뜬다.
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysqldump -uroot \
  --single-transaction --routines --triggers --no-tablespaces --set-gtid-purged=OFF comindata' \
  < /dev/null | gzip > "$file.part"

# 중간에 끊긴 파일을 백업으로 착각하지 않도록, 끝까지 나온 것만 남긴다.
last_line="$(gzip -dc "$file.part" | tail -n 1)"
case "$last_line" in
  "-- Dump completed"*) ;;
  *) echo "백업이 끝까지 나오지 않았습니다." >&2; exit 1 ;;
esac
mv "$file.part" "$file"
echo "백업 완료: $file ($(du -h "$file" | cut -f1))"

# 새 백업이 성공했을 때만 오래된 것을 지운다. 이 스크립트가 만든 이름만 지운다.
find "$dir" -maxdepth 1 -name 'comindata-????????-??????.sql.gz' -mtime +"$keep" -print -delete
