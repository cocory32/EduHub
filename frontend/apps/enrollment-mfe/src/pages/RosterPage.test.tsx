import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { adminEnrollmentApi } from '@eduhub/api-client';
import RosterPage from './RosterPage';

jest.mock('@eduhub/api-client', () => ({
  ...jest.requireActual('@eduhub/api-client'),
  adminEnrollmentApi: { roster: jest.fn(), complete: jest.fn() },
}));
const roster = adminEnrollmentApi.roster as jest.Mock;
const complete = adminEnrollmentApi.complete as jest.Mock;

const rosterData = {
  sessionId: 4,
  courseTitle: 'Git 협업 기초',
  startDate: '2026-11-15',
  capacity: 10,
  confirmed: [
    {
      enrollmentId: 1,
      employeeId: 1,
      employeeNo: 'E1001',
      name: '김사원',
      status: 'CONFIRMED',
    },
  ],
  waiting: [
    {
      enrollmentId: 2,
      employeeId: 2,
      employeeNo: 'E1002',
      name: '이사원',
      status: 'WAITING',
      waitingNumber: 1,
    },
  ],
};

beforeEach(() => {
  roster.mockReset();
  complete.mockReset();
  roster.mockResolvedValue({ data: rosterData } as never);
});

const renderPage = () =>
  render(
    <MemoryRouter initialEntries={['/admin/sessions/4/roster']}>
      <Routes>
        <Route path="/admin/sessions/:sessionId/roster" element={<RosterPage />} />
      </Routes>
    </MemoryRouter>,
  );

test('확정자와 대기 순번을 이름과 함께 보여 준다', async () => {
  renderPage();
  expect(await screen.findByText('김사원 (E1001)')).toBeInTheDocument();
  expect(screen.getByText('대기 1번 · 이사원 (E1002)')).toBeInTheDocument();
  expect(roster).toHaveBeenCalledWith(4);
});

test('선택한 사원을 수료 처리하고 결과를 보여 준다', async () => {
  complete.mockResolvedValue({ data: { completed: [1], failed: [] } } as never);
  renderPage();
  await userEvent.click(await screen.findByLabelText('김사원 선택'));
  await userEvent.click(screen.getByRole('button', { name: '선택한 1명 수료 처리' }));

  expect(complete).toHaveBeenCalledWith(4, { employeeIds: [1] });
  expect(await screen.findByText(/1명을 수료 처리했습니다\./)).toBeInTheDocument();
});

test('시작 전 회차(409)면 서버가 준 이유를 보여 준다', async () => {
  complete.mockRejectedValue(
    Object.assign(new Error('409'), {
      isAxiosError: true,
      response: {
        status: 409,
        data: {
          message: '회차 시작일(2026-11-25) 전에는 수료 처리할 수 없습니다.',
        },
      },
    }),
  );
  renderPage();
  await userEvent.click(await screen.findByLabelText('김사원 선택'));
  await userEvent.click(screen.getByRole('button', { name: '선택한 1명 수료 처리' }));

  expect(await screen.findByText('회차 시작일(2026-11-25) 전에는 수료 처리할 수 없습니다.')).toBeInTheDocument();
});

test('처리하지 못한 사원은 이름과 사유로 보여 준다', async () => {
  complete.mockResolvedValue({
    data: {
      completed: [],
      failed: [
        { employeeId: 1, reason: '이미 수료' },
        { employeeId: 99, reason: '명단에 없음' },
      ],
    },
  } as never);
  renderPage();
  await userEvent.click(await screen.findByLabelText('김사원 선택'));
  await userEvent.click(screen.getByRole('button', { name: '선택한 1명 수료 처리' }));

  expect(await screen.findByText('처리하지 않음: 김사원 (이미 수료)')).toBeInTheDocument();
  expect(screen.getByText('처리하지 않음: 사원 99 (명단에 없음)')).toBeInTheDocument();
});

test('이미 수료한 사원의 체크박스는 비활성이고 수료 표시가 보인다', async () => {
  roster.mockResolvedValue({
    data: {
      ...rosterData,
      confirmed: [{ ...rosterData.confirmed[0], status: 'COMPLETED' }],
    },
  } as never);
  renderPage();

  expect(await screen.findByLabelText('김사원 선택')).toBeDisabled();
  expect(screen.getByText('수료')).toBeInTheDocument();
});

test('사번·이름이 null이어도 깨지지 않고 대체 표시를 보여 준다', async () => {
  roster.mockResolvedValue({
    data: {
      ...rosterData,
      confirmed: [
        {
          enrollmentId: 1,
          employeeId: 5,
          employeeNo: null,
          name: null,
          status: 'CONFIRMED',
        },
      ],
      waiting: [
        {
          enrollmentId: 2,
          employeeId: 6,
          employeeNo: null,
          name: null,
          status: 'WAITING',
          waitingNumber: 1,
        },
      ],
    },
  } as never);
  renderPage();

  expect(await screen.findByText('사원 5 (사번 없음)')).toBeInTheDocument();
  expect(screen.getByText('대기 1번 · 사원 6 (사번 없음)')).toBeInTheDocument();
  expect(screen.getByLabelText('사원 5 선택')).toBeInTheDocument();
});

test('403이면 관리자만 볼 수 있다는 안내를 보여 준다', async () => {
  roster.mockRejectedValue(
    Object.assign(new Error('403'), {
      isAxiosError: true,
      response: { status: 403 },
    }),
  );
  renderPage();
  expect(await screen.findByText('관리자만 볼 수 있습니다.')).toBeInTheDocument();
});
