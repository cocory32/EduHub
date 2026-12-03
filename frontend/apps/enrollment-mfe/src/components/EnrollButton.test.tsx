import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { enrollmentApi } from '../api/clients';
import { useAuth } from '../auth/AuthContext';
import EnrollButton from './EnrollButton';

jest.mock('../api/clients', () => ({ enrollmentApi: { enroll: jest.fn() } }));
jest.mock('../auth/AuthContext', () => ({ useAuth: jest.fn() }));
const enroll = enrollmentApi.enroll as jest.Mock;
const mockUseAuth = useAuth as jest.Mock;
const loggedIn = () =>
  mockUseAuth.mockReturnValue({
    user: { employeeId: 1, name: '김사원', role: 'EMPLOYEE' },
    expired: false,
    login: jest.fn(),
    logout: jest.fn(),
  });

beforeEach(() => {
  enroll.mockReset();
  mockUseAuth.mockReturnValue({ user: null, expired: false, login: jest.fn(), logout: jest.fn() });
});

const renderButton = () =>
  render(
    <MemoryRouter>
      <EnrollButton sessionId={7} />
    </MemoryRouter>,
  );

test('로그인하지 않았으면 신청 대신 로그인으로 안내한다', () => {
  renderButton();
  expect(screen.getByRole('link', { name: '로그인 후 신청' })).toHaveAttribute('href', '/login');
});

test('자리가 있으면 확정 문구를 보여 준다', async () => {
  loggedIn();
  enroll.mockResolvedValue({ data: { id: 3, sessionId: 7, status: 'CONFIRMED' } } as never);

  renderButton();
  await userEvent.click(screen.getByRole('button', { name: '신청' }));

  expect(await screen.findByText('신청이 확정되었습니다.')).toBeInTheDocument();
});

test('정원이 차 있으면 대기 순번을 보여 준다', async () => {
  loggedIn();
  enroll.mockResolvedValue({ data: { id: 3, sessionId: 7, status: 'WAITING', waitingNumber: 2 } } as never);

  renderButton();
  await userEvent.click(screen.getByRole('button', { name: '신청' }));

  expect(enroll).toHaveBeenCalledWith(7);
  expect(await screen.findByText('대기 2번으로 등록되었습니다.')).toBeInTheDocument();
});

const conflict = (code: string, message: string) =>
  Object.assign(new Error('409'), { isAxiosError: true, response: { status: 409, data: { code, message } } });

test.each([
  ['DUPLICATE_ENROLLMENT', '이미 신청한 회차입니다.'],
  ['WAITLIST_FULL', '대기 정원이 가득 차 신청할 수 없습니다.'],
  ['SESSION_CLOSED', '신청할 수 없는 회차입니다.'],
])('409(%s)는 서버가 준 메시지를 그대로 보여 준다', async (code, message) => {
  loggedIn();
  enroll.mockRejectedValue(conflict(code, message));

  renderButton();
  await userEvent.click(screen.getByRole('button', { name: '신청' }));

  expect(await screen.findByText(message)).toBeInTheDocument();
});

test('서버 메시지가 없는 오류는 일반 문구를 보여 준다', async () => {
  loggedIn();
  enroll.mockRejectedValue(new Error('Network Error'));

  renderButton();
  await userEvent.click(screen.getByRole('button', { name: '신청' }));

  expect(await screen.findByText('신청하지 못했습니다.')).toBeInTheDocument();
});

test('신청에 성공하면 onEnrolled로 알린다', async () => {
  loggedIn();
  enroll.mockResolvedValue({ data: { id: 3, sessionId: 7, status: 'CONFIRMED' } } as never);
  const onEnrolled = jest.fn();

  render(
    <MemoryRouter>
      <EnrollButton sessionId={7} onEnrolled={onEnrolled} />
    </MemoryRouter>,
  );
  await userEvent.click(screen.getByRole('button', { name: '신청' }));

  await screen.findByText('신청이 확정되었습니다.');
  expect(onEnrolled).toHaveBeenCalledTimes(1);
});

test('진행 중에는 중복 신청하지 않는다', async () => {
  loggedIn();
  let resolve: (v: unknown) => void = () => undefined;
  enroll.mockReturnValue(new Promise((r) => (resolve = r)));

  renderButton();
  const button = screen.getByRole('button', { name: '신청' });
  await userEvent.dblClick(button);

  expect(enroll).toHaveBeenCalledTimes(1);
  resolve({ data: { id: 3, status: 'CONFIRMED' } });
  await screen.findByText('신청이 확정되었습니다.');
});
