import type { AxiosAdapter, InternalAxiosRequestConfig } from 'axios';
import { http, tokenStore, UNAUTHORIZED_EVENT } from './auth';

// 네트워크 대신 응답을 흉내 내는 어댑터: 받은 요청을 기록하고 정해진 상태 코드로 답한다
let sent: InternalAxiosRequestConfig[] = [];
const respondWith =
  (status: number): AxiosAdapter =>
  async (config) => {
    sent.push(config);
    const response = { data: {}, status, statusText: String(status), headers: {}, config };
    if (status >= 400) throw Object.assign(new Error(`HTTP ${status}`), { isAxiosError: true, response, config });
    return response;
  };

const user = { employeeId: 1, name: '김사원', role: 'EMPLOYEE' as const };

beforeEach(() => {
  sent = [];
  localStorage.clear();
});

test('저장된 토큰을 Authorization 헤더로 붙인다', async () => {
  tokenStore.save('abc.def.ghi', user);
  await http.get('/api/v1/me', { adapter: respondWith(200) });
  expect(sent[0].headers.Authorization).toBe('Bearer abc.def.ghi');
});

test('토큰이 없으면 헤더를 붙이지 않는다', async () => {
  await http.get('/api/v1/courses', { adapter: respondWith(200) });
  expect(sent[0].headers.Authorization).toBeUndefined();
});

test('401이면 토큰을 지우고 로그인 필요 이벤트를 보낸다', async () => {
  tokenStore.save('expired', user);
  const listener = jest.fn();
  window.addEventListener(UNAUTHORIZED_EVENT, listener);

  await expect(http.get('/api/v1/me', { adapter: respondWith(401) })).rejects.toThrow('HTTP 401');

  expect(tokenStore.get()).toBeNull();
  expect(listener).toHaveBeenCalledTimes(1);
  window.removeEventListener(UNAUTHORIZED_EVENT, listener);
});

test('토큰 없이 받은 401(로그인 실패)은 만료 이벤트를 보내지 않는다', async () => {
  const listener = jest.fn();
  window.addEventListener(UNAUTHORIZED_EVENT, listener);

  await expect(http.post('/api/v1/auth/login', {}, { adapter: respondWith(401) })).rejects.toThrow('HTTP 401');

  expect(listener).not.toHaveBeenCalled();
  window.removeEventListener(UNAUTHORIZED_EVENT, listener);
});

test('요청 중에 토큰이 바뀌었다면 늦게 온 옛 401이 새 토큰을 지우지 않는다', async () => {
  tokenStore.save('old', user);
  const listener = jest.fn();
  window.addEventListener(UNAUTHORIZED_EVENT, listener);
  const adapter: AxiosAdapter = async (config) => {
    tokenStore.save('new', user); // 응답이 오기 전에 새로 로그인
    return respondWith(401)(config);
  };

  await expect(http.get('/api/v1/me', { adapter })).rejects.toThrow('HTTP 401');

  expect(tokenStore.get()).toBe('new');
  expect(listener).not.toHaveBeenCalled();
  window.removeEventListener(UNAUTHORIZED_EVENT, listener);
});

test('403(권한 없음)은 로그아웃시키지 않는다', async () => {
  tokenStore.save('valid', user);
  await expect(http.get('/api/v1/admin/sessions/1/roster', { adapter: respondWith(403) })).rejects.toThrow('HTTP 403');
  expect(tokenStore.get()).toBe('valid');
});
