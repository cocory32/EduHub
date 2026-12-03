import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { authApi, tokenStore, UNAUTHORIZED_EVENT } from '@eduhub/api-client';
import { AuthProvider, useAuth } from './AuthContext';
import LoginPage from '../pages/LoginPage';
import { RequireAuth } from './RequireAuth';

jest.mock('@eduhub/api-client', () => ({
  ...jest.requireActual('@eduhub/api-client'),
  authApi: { login: jest.fn(), me: jest.fn() },
}));
const login = authApi.login as jest.Mock;

const employee = { employeeId: 1, name: '김사원', role: 'EMPLOYEE' as const };
const admin = { employeeId: 9, name: '관리자', role: 'ADMIN' as const };

function Where() {
  return <p>{`at ${useLocation().pathname}`}</p>;
}
function LogoutButton() {
  const { logout } = useAuth();
  return <button onClick={logout}>로그아웃</button>;
}

const renderApp = (path: string) =>
  render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <Where />
        <LogoutButton />
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/courses" element={<p>목록 화면</p>} />
          <Route
            path="/my/enrollments"
            element={
              <RequireAuth>
                <p>내 신청 화면</p>
              </RequireAuth>
            }
          />
          <Route
            path="/admin/courses/new"
            element={
              <RequireAuth admin>
                <p>관리자 화면</p>
              </RequireAuth>
            }
          />
        </Routes>
      </AuthProvider>
    </MemoryRouter>,
  );

const submitLogin = async () => {
  await userEvent.type(screen.getByLabelText(/사번/), 'E1001');
  await userEvent.type(screen.getByLabelText(/비밀번호/), 'pw');
  await userEvent.click(screen.getByRole('button', { name: '로그인' }));
};
const httpError = (status: number, data?: unknown) =>
  Object.assign(new Error(String(status)), { isAxiosError: true, response: { status, data } });

beforeEach(() => {
  localStorage.clear();
  login.mockReset();
  // 토큰이 있으면 AuthProvider가 시작할 때 me()로 확인한다 (유효한 토큰으로 흉내)
  (authApi.me as jest.Mock).mockReset().mockImplementation(async () => ({ data: tokenStore.user() }));
});

test('로그인하지 않고 보호 화면을 열면 로그인 후 원래 가려던 곳으로 돌아간다', async () => {
  login.mockResolvedValue({ data: { accessToken: 'tok', expiresIn: 3600, user: employee } } as never);
  renderApp('/my/enrollments');
  expect(screen.getByText('at /login')).toBeInTheDocument();

  await submitLogin();

  expect(await screen.findByText('내 신청 화면')).toBeInTheDocument();
  expect(tokenStore.get()).toBe('tok');
});

test('새로고침 후 서버의 사용자 정보(me)로 저장된 사용자도 바꾼다 (remote가 tokenStore를 읽으므로)', async () => {
  tokenStore.save('tok', admin); // 관리자 권한이 서버에서 회수된 상황
  (authApi.me as jest.Mock).mockResolvedValue({ data: employee });
  renderApp('/courses');

  await waitFor(() => expect(tokenStore.user()?.role).toBe('EMPLOYEE'));
  expect(tokenStore.get()).toBe('tok');
});

test('직접 로그인 화면으로 왔으면 로그인 후 목록으로 간다', async () => {
  login.mockResolvedValue({ data: { accessToken: 'tok', user: employee } } as never);
  renderApp('/login');

  await submitLogin();

  expect(await screen.findByText('목록 화면')).toBeInTheDocument();
});

test('로그아웃하면 토큰을 지우고 로그인 화면으로 간다', async () => {
  tokenStore.save('tok', employee);
  renderApp('/my/enrollments');
  expect(screen.getByText('내 신청 화면')).toBeInTheDocument();

  await userEvent.click(screen.getByRole('button', { name: '로그아웃' }));

  expect(tokenStore.get()).toBeNull();
  expect(screen.getByText('at /login')).toBeInTheDocument();
});

test('로그인 실패 401은 자격 증명 문구를 보여 준다', async () => {
  login.mockRejectedValue(httpError(401));
  renderApp('/login');

  await submitLogin();

  expect(await screen.findByText('사번 또는 비밀번호가 올바르지 않습니다.')).toBeInTheDocument();
});

test('서버 오류 500은 자격 증명 문구가 아니라 일반 오류 문구를 보여 준다', async () => {
  login.mockRejectedValue(httpError(500));
  renderApp('/login');

  await submitLogin();

  expect(await screen.findByText('로그인하지 못했습니다. 잠시 후 다시 시도하세요.')).toBeInTheDocument();
  expect(screen.queryByText('사번 또는 비밀번호가 올바르지 않습니다.')).not.toBeInTheDocument();
});

test('서버가 준 오류 메시지가 있으면 그것을 보여 준다', async () => {
  login.mockRejectedValue(httpError(503, { message: '점검 중입니다.' }));
  renderApp('/login');

  await submitLogin();

  expect(await screen.findByText('점검 중입니다.')).toBeInTheDocument();
});

test('RequireAuth admin은 사원을 막고, 관리자는 통과시킨다', () => {
  tokenStore.save('tok', employee);
  const { unmount } = renderApp('/admin/courses/new');
  expect(screen.getByRole('alert')).toHaveTextContent('관리자만 사용할 수 있는 화면입니다.');
  expect(screen.queryByText('관리자 화면')).not.toBeInTheDocument();
  unmount();

  tokenStore.save('tok', admin);
  renderApp('/admin/courses/new');
  expect(screen.getByText('관리자 화면')).toBeInTheDocument();
});

test('만료로 로그인 화면에 오면 만료 안내를 보여 준다', () => {
  tokenStore.save('tok', employee);
  renderApp('/my/enrollments');

  act(() => {
    window.dispatchEvent(new CustomEvent(UNAUTHORIZED_EVENT));
  });

  expect(screen.getByText('at /login')).toBeInTheDocument();
  expect(screen.getByText('로그인이 만료되었습니다. 다시 로그인하세요.')).toBeInTheDocument();
});
