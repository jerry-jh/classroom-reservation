#!/usr/bin/env bash
# 밖에서 사이트가 열리는지 확인하고, 상태가 바뀌었을 때만 디스코드로 알린다.
# GitHub Actions(.github/workflows/uptime.yml)가 실행한다. 서버가 통째로 죽어도 알 수 있다.
# 환경변수: SITE_URL, DISCORD_WEBHOOK_URL (하나라도 없으면 아무것도 하지 않는다)
#           STATE_FILE  지난번 상태(up 또는 down)를 적어 두는 파일
set -euo pipefail
if [ -z "${SITE_URL:-}" ] || [ -z "${DISCORD_WEBHOOK_URL:-}" ]; then
  echo "SITE_URL이나 DISCORD_WEBHOOK_URL이 없어 건너뜁니다."; exit 0
fi

before="$(cat "$STATE_FILE" 2>/dev/null || echo up)"

# 잠깐의 네트워크 문제나 배포 중 재시작으로 울리지 않도록 3번 모두 실패해야 장애로 본다.
now=down
for try in 1 2 3; do
  code="$(curl -sS -o /dev/null -w '%{http_code}' --max-time 15 "$SITE_URL")" || true
  echo "$try번째 확인: ${code:-000}"
  if [ "$code" = 200 ]; then now=up; break; fi
  if [ "$try" -lt 3 ]; then sleep "${RETRY_SECONDS:-45}"; fi
done

if [ "$now" = "$before" ]; then echo "상태가 그대로입니다: $now"; exit 0; fi

if [ "$now" = down ]; then
  text="🔴 사이트에 접속할 수 없습니다. (밖에서 3번 확인, 마지막 응답 코드 ${code:-000}) 서버가 켜져 있는지 확인해 주세요."
else
  text="🟢 사이트에 다시 접속됩니다."
fi
# 보내기에 실패하면 여기서 멈춘다. 상태를 적지 않았으므로 다음 실행 때 다시 보낸다.
jq -n --arg content "$text" '{content: $content, allowed_mentions: {parse: []}}' |
  curl -sS --fail -o /dev/null --max-time 15 --retry 2 -H 'Content-Type: application/json' -d @- "$DISCORD_WEBHOOK_URL"
echo "$now" > "$STATE_FILE"
echo "알림을 보냈습니다: $before -> $now"
