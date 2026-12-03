import { act, render, screen } from '@testing-library/react';
import { MemoryRouter, useLocation } from 'react-router-dom';
import { UNAUTHORIZED_EVENT } from '@eduhub/api-client';
import { AuthProvider } from './AuthContext';

jest.mock('@eduhub/api-client', () => ({
  ...jest.requireActual('@eduhub/api-client'),
  authApi: { login: jest.fn(), me: jest.fn() },
}));

/** 지금 주소와 이동 상태를 글자로 보여 준다 */
function Where() {
  const { pathname, state } = useLocation();
  return <p>{`${pathname} ${JSON.stringify(state)}`}</p>;
}
const renderAt = (path: string) =>
  render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <Where />
      </AuthProvider>
    </MemoryRouter>,
  );
const fire401 = () =>
  act(() => {
    window.dispatchEvent(new CustomEvent(UNAUTHORIZED_EVENT));
  });

beforeEach(() => localStorage.clear());

test('401이 오면 로그인 화면으로, 원래 가려던 곳을 기억한다', () => {
  renderAt('/my/enrollments');
  fire401();
  expect(screen.getByText('/login {"from":"/my/enrollments"}')).toBeInTheDocument();
});

test('이미 로그인 화면이면 401이 더 와도 원래 가려던 곳을 /login으로 덮지 않는다', () => {
  renderAt('/my/enrollments');
  fire401();
  fire401(); // 두 번째 401 (예: /me 확인)
  expect(screen.getByText('/login {"from":"/my/enrollments"}')).toBeInTheDocument();
});
