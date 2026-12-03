import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { enrollmentApi } from '@eduhub/api-client';
import MyEnrollmentsPage from './MyEnrollmentsPage';

jest.mock('@eduhub/api-client', () => ({
  ...jest.requireActual('@eduhub/api-client'),
  enrollmentApi: { getMyEnrollments: jest.fn(), cancel: jest.fn() },
}));
const getMy = enrollmentApi.getMyEnrollments as jest.Mock;
const cancel = enrollmentApi.cancel as jest.Mock;

const row = (over: object) => ({
  enrollmentId: 1,
  sessionId: 1,
  courseTitle: 'Spring Boot 입문',
  startDate: '2026-12-01',
  place: '본관 3층',
  status: 'CONFIRMED',
  ...over,
});

beforeEach(() => {
  getMy.mockReset();
  cancel.mockReset();
  getMy.mockResolvedValue({ data: [row({})] } as never);
  jest.spyOn(window, 'confirm').mockReturnValue(true);
});
afterEach(() => jest.restoreAllMocks());

const renderPage = () =>
  render(
    <MemoryRouter>
      <MyEnrollmentsPage />
    </MemoryRouter>,
  );

test('상태 필터를 고르면 그 status로 조회한다', async () => {
  renderPage();
  await screen.findByText('Spring Boot 입문');
  expect(getMy).toHaveBeenLastCalledWith(undefined);

  await userEvent.click(screen.getByRole('combobox', { name: '상태' }));
  await userEvent.click(await screen.findByRole('option', { name: '대기' }));

  expect(getMy).toHaveBeenLastCalledWith('WAITING');
});

test('대기 상태는 순번을 보여 준다', async () => {
  getMy.mockResolvedValue({
    data: [row({ status: 'WAITING', waitingNumber: 2 })],
  } as never);
  renderPage();
  expect(await screen.findByText('대기 2번')).toBeInTheDocument();
});

test('취소하면 목록을 다시 불러온다', async () => {
  cancel.mockResolvedValue({ data: {} } as never);
  renderPage();
  await userEvent.click(await screen.findByRole('button', { name: '취소' }));

  expect(cancel).toHaveBeenCalledWith(1);
  await screen.findByText('Spring Boot 입문');
  expect(getMy).toHaveBeenCalledTimes(2);
});

test('확인창에서 아니오를 고르면 취소하지 않는다', async () => {
  (window.confirm as jest.Mock).mockReturnValue(false);
  renderPage();
  await userEvent.click(await screen.findByRole('button', { name: '취소' }));

  expect(cancel).not.toHaveBeenCalled();
});

test('취소 기한이 지났으면(409) 서버가 준 이유를 보여 주고 목록은 다시 부르지 않는다', async () => {
  cancel.mockRejectedValue(
    Object.assign(new Error('409'), {
      isAxiosError: true,
      response: {
        status: 409,
        data: { message: '시작 하루 전까지만 취소할 수 있습니다.' },
      },
    }),
  );
  renderPage();
  await userEvent.click(await screen.findByRole('button', { name: '취소' }));

  expect(await screen.findByText('시작 하루 전까지만 취소할 수 있습니다.')).toBeInTheDocument();
  expect(getMy).toHaveBeenCalledTimes(1);
});
