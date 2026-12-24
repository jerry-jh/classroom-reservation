// 로컬 부하 테스트. 실행 방법은 README의 "부하 테스트"를 본다.
// 네 가지 요청을 20명이 30초씩 차례로 보낸다. 섞지 않아야 어느 요청이 느린지 알 수 있다.
import http from 'k6/http';
import exec from 'k6/execution';
import { check } from 'k6';

const API = `${__ENV.BASE_URL || 'http://app:8080'}/api`;
const VUS = 20, SECONDS = Number(__ENV.SECONDS || 30), ROOMS = 10, SEED = 1000;
// setup에서 로그인한 세션을 모든 가상 사용자가 같이 쓴다. (로그인 속도를 재는 테스트가 아니다)
const params = (cookie) => ({ headers: { 'Content-Type': 'application/json', Cookie: cookie } });

const NAMES = {
  listByRoom: '강의실별 예약 조회 (1곳 100건)',
  listAll: '전체 예약 조회 (1000건)',
  createManyRooms: '예약 생성 (강의실 10곳에 나눠서)',
  createOneRoom: '예약 생성 (강의실 1곳에 몰아서)',
};

export const options = {
  scenarios: {},
  thresholds: { checks: ['rate>0.99'] },
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
  setupTimeout: '5m',
};
Object.keys(NAMES).forEach((name, i) => {
  options.scenarios[name] = {
    executor: 'constant-vus', exec: name, vus: VUS, duration: `${SECONDS}s`,
    startTime: `${i * (SECONDS + 10)}s`, gracefulStop: '9s',
  };
  // 아래 두 줄은 합격 기준이 아니라, 요청 종류별 수치를 결과에 나오게 하는 k6의 방법이다.
  options.thresholds[`http_req_duration{scenario:${name}}`] = ['max>=0'];
  options.thresholds[`http_req_failed{scenario:${name}}`] = ['rate>=0'];
});

function post(cookie, path, body) {
  return http.post(API + path, JSON.stringify(body), params(cookie));
}

// n번째 1시간짜리 칸. 칸 번호가 다르면 시간이 겹치지 않는다.
function reservation(data, roomId, n) {
  const start = new Date(Date.UTC(2030, 0, 1) + n * 3600e3).toISOString().slice(0, 19);
  const end = new Date(Date.UTC(2030, 0, 1) + (n + 1) * 3600e3).toISOString().slice(0, 19);
  return {
    roomId: { roomId }, companions: [data.userId],
    startTime: start, endTime: end, reservationDate: start.slice(0, 10),
  };
}

export function setup() {
  const login = http.post(`${API}/login`, { userEmail: __ENV.ADMIN_EMAIL, password: __ENV.ADMIN_PASSWORD });
  if (login.status !== 200) throw new Error(`로그인 실패: ${login.status} ${login.body}`);
  const userId = login.json('userId');
  const cookie = `JSESSIONID=${login.cookies.JSESSIONID[0].value}`;
  const facilityId = post(cookie, '/facilities', { facilityName: '부하테스트관' }).json('facilityId');
  const roomIds = [];
  for (let i = 0; i < ROOMS; i++) {
    roomIds.push(post(cookie, '/rooms', { roomName: `L${i}`, roomCapacity: 30, facilityId: { facilityId } }).json('roomId'));
  }
  const data = { cookie, userId, roomIds };
  for (let i = 0; i < SEED; i++) {
    const res = post(cookie, '/reservations', reservation(data, roomIds[i % ROOMS], Math.floor(i / ROOMS)));
    if (res.status !== 201) throw new Error(`준비 실패: ${res.status} ${res.body}`);
  }
  return data;
}

export function listByRoom(data) {
  const res = http.get(`${API}/reservations/room/${data.roomIds[exec.scenario.iterationInTest % ROOMS]}`, params(data.cookie));
  check(res, { '200': (r) => r.status === 200 });
}

export function listAll(data) {
  check(http.get(`${API}/reservations`, params(data.cookie)), { '200': (r) => r.status === 200 });
}

export function createManyRooms(data) {
  const i = exec.scenario.iterationInTest;
  const res = post(data.cookie, '/reservations', reservation(data, data.roomIds[i % ROOMS], SEED + i));
  check(res, { '201': (r) => r.status === 201 });
}

export function createOneRoom(data) {
  const res = post(data.cookie, '/reservations', reservation(data, data.roomIds[0], 100000 + exec.scenario.iterationInTest));
  check(res, { '201': (r) => r.status === 201 });
}

export function handleSummary(data) {
  const ms = (v) => `${v.toFixed(0)}ms`;
  let out = `\n동시 사용자 ${VUS}명, 요청 종류마다 ${SECONDS}초\n\n`
    + '| 요청 | 초당 처리 | p50 | p95 | p99 | 최대 | 실패율 |\n|---|---|---|---|---|---|---|\n';
  for (const [name, label] of Object.entries(NAMES)) {
    const t = data.metrics[`http_req_duration{scenario:${name}}`].values;
    const f = data.metrics[`http_req_failed{scenario:${name}}`].values;
    out += `| ${label} | ${((f.passes + f.fails) / SECONDS).toFixed(0)}건 | ${ms(t.med)} | ${ms(t['p(95)'])} `
      + `| ${ms(t['p(99)'])} | ${ms(t.max)} | ${(f.rate * 100).toFixed(2)}% (${f.passes}/${f.passes + f.fails}) |\n`;
  }
  return { stdout: `${out}\n` };
}
