// 화면 전체. 서버에서 받은 글자는 항상 textContent로 넣는다. (innerHTML을 쓰면 남이 쓴 글이 코드로 실행될 수 있다)
const $ = (id) => document.getElementById(id);
const STATUS = { RESERVED: '예약됨', IN_USE: '사용 중', AVAILABLE: '종료' };
const OPEN = 8, CLOSE = 22; // 시간표에 기본으로 보이는 시간. 이 밖의 예약이 있으면 늘어난다.

let me = null, rooms = [], reservations = [];

// ---- 도우미 ----

function el(tag, props = {}, ...children) {
    const node = Object.assign(document.createElement(tag), props);
    node.append(...children.filter((c) => c != null));
    return node;
}

let toastTimer;
function toast(message) {
    $('toast').textContent = message;
    $('toast').hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { $('toast').hidden = true; }, 4000);
}

async function api(method, path, body) {
    const options = { method, headers: {} };
    if (body instanceof URLSearchParams) options.body = body; // 로그인만 폼 형식
    else if (body) {
        options.headers['Content-Type'] = 'application/json';
        options.body = JSON.stringify(body);
    }
    let response;
    try {
        response = await fetch('/api' + path, options);
    } catch {
        throw new Error('서버에 연결할 수 없습니다. 잠시 뒤 다시 시도해 주세요.');
    }
    const text = await response.text();
    let data = text;
    try { data = JSON.parse(text); } catch { /* 삭제 응답은 JSON이 아니라 글자다 */ }
    if (response.ok) return data;
    if (response.status === 401 && me) showAuth(); // 쓰는 도중 로그인이 풀림
    throw new Error(data.message || '요청을 처리하지 못했습니다.');
}

// 처리하는 동안 버튼을 잠가 두 번 눌리지 않게 하고, 오류는 화면에 알린다.
async function run(button, work, onError = toast) {
    if (button) button.disabled = true;
    try { await work(); } catch (e) { onError(e.message); } finally { if (button) button.disabled = false; }
}

function onSubmit(id, work, onError) {
    $(id).addEventListener('submit', (event) => {
        event.preventDefault();
        const form = event.target;
        run(form.querySelector('.primary'), () => work(Object.fromEntries(new FormData(form)), form), onError);
    });
}

const pad = (n) => String(n).padStart(2, '0');
const dateText = (d) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
const minutes = (hhmm) => Number(hhmm.slice(0, 2)) * 60 + Number(hhmm.slice(3, 5));
const timeText = (m) => `${pad(Math.floor(m / 60))}:${pad(m % 60)}`;
const endMinutes = (r) => (minutes(r.endTime) > minutes(r.startTime) ? minutes(r.endTime) : 24 * 60); // 자정을 넘기는 예약
const isMine = (r) => r.userId?.userId === me.userId;
const roomLabel = (room) => (room ? `${room.facilityId?.facilityName ?? ''} ${room.roomName}`.trim() : '삭제된 강의실');

function fillList(id, items, emptyText) {
    $(id).replaceChildren(...(items.length ? items : [el('li', { className: 'empty', textContent: emptyText })]));
}

function item(title, detail, ...buttons) {
    return el('li', {}, el('div', { className: 'body' }, title, el('small', { textContent: detail })), ...buttons);
}

// ---- 로그인 ----

function showAuth(form = 'login') {
    me = null;
    if ($('reserve-dialog').open) $('reserve-dialog').close();
    $('app').hidden = true;
    $('auth').hidden = false;
    $('login-form').hidden = form !== 'login';
    $('signup-form').hidden = form !== 'signup';
}

async function enter() {
    me = await api('GET', '/users/me');
    $('my-name').textContent = `${me.userName} 님`;
    $('admin-tab').hidden = !me.admin;
    $('auth').hidden = true;
    $('app').hidden = false;
    $('day').value = dateText(new Date());
    await openTab('timetable');
}

const login = (userEmail, password) => api('POST', '/login', new URLSearchParams({ userEmail, password }));

onSubmit('login-form', async ({ userEmail, password }, form) => {
    await login(userEmail, password);
    form.reset();
    await enter();
});
onSubmit('signup-form', async (data, form) => {
    await api('POST', '/users', data);
    await login(data.userEmail, data.password);
    form.reset();
    await enter();
});
document.querySelectorAll('[data-auth]').forEach((b) => b.addEventListener('click', () => showAuth(b.dataset.auth)));
$('logout').addEventListener('click', () => run($('logout'), async () => {
    await api('POST', '/logout');
    showAuth();
}));

// ---- 탭 ----

const loaders = { timetable: loadTimetable, mine: loadMine, posts: loadPosts, admin: loadAdmin };

async function openTab(name) {
    for (const button of $('tabs').children) {
        if (button.dataset.tab === name) button.setAttribute('aria-current', 'page');
        else button.removeAttribute('aria-current');
        $(button.dataset.tab).hidden = button.dataset.tab !== name;
    }
    await loaders[name]();
}
$('tabs').addEventListener('click', (e) => {
    if (e.target.dataset.tab) run(null, () => openTab(e.target.dataset.tab));
});

async function loadReservations() {
    [rooms, reservations] = await Promise.all([api('GET', '/rooms'), api('GET', '/reservations')]);
    rooms.sort((a, b) => roomLabel(a).localeCompare(roomLabel(b), 'ko', { numeric: true }));
}

// ---- 시간표 ----

async function loadTimetable() {
    await loadReservations();
    drawTimetable();
}

function drawTimetable() {
    const day = $('day').value;
    const today = reservations.filter((r) => r.reservationDate === day);
    if (!rooms.length) {
        $('grid').replaceChildren(el('p', {
            className: 'empty',
            textContent: me.admin ? '강의실이 없습니다. 관리 탭에서 시설과 강의실을 추가하세요.' : '아직 등록된 강의실이 없습니다.',
        }));
        return;
    }
    const first = Math.min(OPEN, ...today.map((r) => Math.floor(minutes(r.startTime) / 60)));
    const last = Math.max(CLOSE, ...today.map((r) => Math.ceil(endMinutes(r) / 60)));
    const hours = Array.from({ length: last - first }, (_, i) => first + i);
    const percent = (m) => `${((m - first * 60) / ((last - first) * 60)) * 100}%`;

    $('grid').style.setProperty('--hours', hours.length);
    const head = el('div', { className: 'row' }, el('div', { className: 'room' }),
        el('div', { className: 'hours' }, ...hours.map((h) => el('span', { textContent: `${h}시` }))));

    const now = new Date(), nowMinutes = now.getHours() * 60 + now.getMinutes();
    const showNow = day === dateText(now) && nowMinutes >= first * 60 && nowMinutes < last * 60;

    $('grid').replaceChildren(head, ...rooms.map((room) => {
        const track = el('div', { className: 'track' }, ...hours.map((h) => {
            const slot = el('button', { className: 'slot', onclick: () => openReserve(room.roomId, h) });
            slot.setAttribute('aria-label', `${roomLabel(room)} ${h}시 예약하기`);
            return slot;
        }));
        for (const r of today.filter((x) => x.roomId?.roomId === room.roomId)) {
            const mine = isMine(r), canCancel = mine || me.admin;
            const text = `${mine ? '내 예약' : r.userId?.userName ?? '알 수 없음'}\n${r.startTime}~${r.endTime}`;
            const block = el(canCancel ? 'button' : 'div', {
                className: `block${mine ? ' mine' : ''}`, textContent: text,
                title: `${text.replace('\n', ' ')} (${STATUS[r.reservationStatus] ?? ''})`,
            });
            if (canCancel) block.onclick = () => cancel(block, r, loadTimetable);
            block.style.left = percent(minutes(r.startTime));
            block.style.width = `calc(${percent(endMinutes(r))} - ${percent(minutes(r.startTime))} - 1px)`;
            track.append(block);
        }
        if (showNow) {
            const line = el('div', { className: 'now' });
            line.style.left = percent(nowMinutes);
            track.append(line);
        }
        return el('div', { className: 'row' },
            el('div', { className: 'room' }, room.roomName,
                el('small', { textContent: `${room.facilityId?.facilityName ?? ''} · ${room.roomCapacity}명` })), track);
    }));
}

function moveDay(days) {
    const [y, m, d] = $('day').value.split('-').map(Number);
    $('day').value = dateText(new Date(y, m - 1, d + days));
    run(null, loadTimetable);
}
$('prev-day').addEventListener('click', () => moveDay(-1));
$('next-day').addEventListener('click', () => moveDay(1));
$('today').addEventListener('click', () => { $('day').value = dateText(new Date()); run(null, loadTimetable); });
$('day').addEventListener('change', () => {
    if (!$('day').value) $('day').value = dateText(new Date()); // 날짜를 지우면 오늘로
    run(null, loadTimetable);
});

function cancel(button, r, reload) {
    const who = isMine(r) ? '' : `${r.userId?.userName ?? '알 수 없음'} 님의 `;
    if (!confirm(`${who}예약을 취소할까요?\n${roomLabel(r.roomId)} · ${r.reservationDate} ${r.startTime}~${r.endTime}`)) return;
    run(button, async () => {
        await api('DELETE', `/reservations/${r.reservationId}`);
        toast('예약을 취소했습니다.');
        await reload();
    });
}

// ---- 예약하기 창 ----

const reserveForm = $('reserve-form').elements;
for (let m = 0; m < 24 * 60; m += 30) reserveForm.start.append(new Option(timeText(m), m));
for (let m = 30; m < 24 * 60; m += 30) reserveForm.end.append(new Option(timeText(m), m));

function openReserve(roomId, hour) {
    if (!rooms.length) return toast('예약할 강의실이 없습니다.');
    reserveForm.roomId.replaceChildren(...rooms.map((r) => new Option(`${roomLabel(r)} (${r.roomCapacity}명)`, r.roomId)));
    reserveForm.roomId.value = roomId;
    reserveForm.date.value = $('day').value;
    reserveForm.start.value = hour * 60;
    reserveForm.end.value = Math.min((hour + 1) * 60, 23.5 * 60);
    $('reserve-error').textContent = '';
    $('reserve-dialog').showModal();
}
$('new-reservation').addEventListener('click', () =>
    openReserve(rooms[0]?.roomId, Math.min(Math.max(new Date().getHours() + 1, OPEN), CLOSE - 1)));
$('reserve-close').addEventListener('click', () => $('reserve-dialog').close());

onSubmit('reserve-form', async ({ roomId, date, start, end }) => {
    await api('POST', '/reservations', {
        roomId: { roomId: Number(roomId) },
        startTime: `${date}T${timeText(Number(start))}:00`,
        endTime: `${date}T${timeText(Number(end))}:00`,
        reservationDate: date,
    });
    $('reserve-dialog').close();
    $('day').value = date;
    toast('예약했습니다.');
    await loadTimetable();
}, (message) => {
    // 창이 열려 있으면 토스트가 창 뒤에 가려지므로 창 안에 보여 준다.
    if ($('reserve-dialog').open) $('reserve-error').textContent = message;
    else toast(message);
});

// ---- 내 예약 ----

async function loadMine() {
    const list = await api('GET', `/reservations/user/${me.userId}`);
    list.sort((a, b) => `${b.reservationDate}${b.startTime}`.localeCompare(`${a.reservationDate}${a.startTime}`));
    fillList('my-list', list.map((r) => item(
        `${r.reservationDate} ${r.startTime}~${r.endTime}`,
        `${roomLabel(r.roomId)} · ${STATUS[r.reservationStatus] ?? ''}`,
        r.reservationStatus === 'AVAILABLE' ? null
            : el('button', { className: 'danger', textContent: '예약 취소', onclick: (e) => cancel(e.target, r, loadMine) }),
    )), '예약이 없습니다. 시간표에서 빈칸을 눌러 예약하세요.');
}

// ---- 건의사항 ----

async function loadPosts() {
    const list = await api('GET', '/posts');
    list.sort((a, b) => b.postId - a.postId);
    fillList('post-list', list.map((p) => item(
        `${p.postTitle}\n${p.postContent}`, `${p.userId?.userName ?? '알 수 없음'} · ${p.postDate.slice(0, 16).replace('T', ' ')}`,
        !isMine(p) && !me.admin ? null : el('button', {
            className: 'danger', textContent: '삭제', onclick: (e) => {
                if (confirm(`"${p.postTitle}" 건의사항을 삭제할까요?`)) {
                    run(e.target, async () => { await api('DELETE', `/posts/${p.postId}`); await loadPosts(); });
                }
            },
        }),
    )), '아직 건의사항이 없습니다.');
}
onSubmit('post-form', async (data, form) => {
    await api('POST', '/posts', data);
    form.reset();
    toast('건의사항을 올렸습니다.');
    await loadPosts();
});

// ---- 관리 ----

async function loadAdmin() {
    const [facilities, users, admins] = await Promise.all(
        [api('GET', '/facilities'), api('GET', '/users'), api('GET', '/admins'), loadReservations()]);
    fillList('facility-list', facilities.map((f) => item(f.facilityName,
        `강의실 ${rooms.filter((r) => r.facilityId?.facilityId === f.facilityId).length}곳`)), '시설이 없습니다. 시설을 먼저 추가하세요.');
    $('room-form').elements.facilityId.replaceChildren(...facilities.map((f) => new Option(f.facilityName, f.facilityId)));
    fillList('room-list', rooms.map((r) => item(roomLabel(r), `${r.roomCapacity}명`,
        el('button', { className: 'danger', textContent: '삭제', onclick: (e) => deleteRoom(e.target, r) }))), '강의실이 없습니다.');
    fillList('user-list', users.map((u) => {
        const isAdmin = admins.some((a) => a.userId?.userId === u.userId);
        return item(u.userName, `${u.userEmail}${isAdmin ? ' · 관리자' : ''}`, isAdmin ? null
            : el('button', { textContent: '관리자로 지정', onclick: (e) => makeAdmin(e.target, u) }));
    }), '회원이 없습니다.');
}

function deleteRoom(button, room) {
    const count = reservations.filter((r) => r.roomId?.roomId === room.roomId).length;
    if (count) return toast(`예약이 ${count}건 있어서 삭제할 수 없습니다. 예약을 먼저 취소하세요.`);
    if (!confirm(`${roomLabel(room)}을(를) 삭제할까요?`)) return;
    run(button, async () => { await api('DELETE', `/rooms/${room.roomId}`); await loadAdmin(); });
}

function makeAdmin(button, user) {
    if (!confirm(`${user.userName}(${user.userEmail}) 님을 관리자로 지정할까요?\n모든 예약과 강의실을 관리할 수 있게 됩니다.`)) return;
    run(button, async () => {
        await api('POST', '/admins', { userId: user.userId });
        toast('관리자로 지정했습니다. 그 회원이 다시 로그인하면 적용됩니다.');
        await loadAdmin();
    });
}

onSubmit('facility-form', async (data, form) => {
    await api('POST', '/facilities', data);
    form.reset();
    await loadAdmin();
});
onSubmit('room-form', async (data, form) => {
    await api('POST', '/rooms', {
        roomName: data.roomName, roomCapacity: Number(data.roomCapacity), facilityId: { facilityId: Number(data.facilityId) },
    });
    form.elements.roomName.value = '';
    await loadAdmin();
});

// 이미 로그인한 세션이 있으면 바로 들어간다.
enter().catch((e) => {
    if (e.message !== '로그인이 필요합니다.') toast(e.message);
    showAuth();
});
