import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useCourses } from '../hooks/useCourses';
import { useCourseDetail } from '../hooks/useCourseDetail';
import AdminCoursesPage from './AdminCoursesPage';

// 화면 테스트는 훅을 mock한다
jest.mock('../hooks/useCourses');
jest.mock('../hooks/useCourseDetail');
const mockUseCourses = useCourses as jest.Mock;
const mockUseCourseDetail = useCourseDetail as jest.Mock;

const renderPage = () =>
  render(
    <MemoryRouter initialEntries={['/admin/courses']}>
      <Routes>
        <Route path="/admin/courses" element={<AdminCoursesPage />} />
        <Route path="/admin/courses/new" element={<p>등록 화면</p>} />
        <Route path="/admin/courses/:courseId/edit" element={<p>수정 화면</p>} />
        <Route path="/admin/sessions/:sessionId/roster" element={<p>명단 화면</p>} />
      </Routes>
    </MemoryRouter>,
  );

beforeEach(() => {
  mockUseCourses.mockReturnValue({
    data: {
      content: [{ id: 1, title: 'Spring Boot 입문', category: 'BACKEND', status: 'OPEN', sessionCount: 1 }],
      page: 0,
      size: 10,
      totalElements: 1,
    },
    loading: false,
    error: undefined,
  });
  mockUseCourseDetail.mockReturnValue({
    data: {
      id: 1,
      title: 'Spring Boot 입문',
      status: 'OPEN',
      sessions: [{ id: 7, startDate: '2026-12-10', place: '본사 2층', capacity: 10, remainingSeats: 4 }],
    },
    loading: false,
    error: undefined,
    reload: jest.fn(),
  });
});

afterEach(() => jest.clearAllMocks());

test('과정을 고르기 전에는 회차를 불러오지도 보여 주지도 않는다', () => {
  renderPage();

  expect(screen.getByText('Spring Boot 입문')).toBeInTheDocument();
  expect(screen.getByText('운영중')).toBeInTheDocument();
  expect(mockUseCourseDetail).not.toHaveBeenCalled();
  expect(screen.queryByText('명단·수료')).not.toBeInTheDocument();
});

test('키보드(Enter)로도 과정을 고를 수 있다', async () => {
  renderPage();
  screen.getByText('Spring Boot 입문').closest('tr')!.focus();
  await userEvent.keyboard('{Enter}');

  expect(mockUseCourseDetail).toHaveBeenCalledWith(1);
});

test('종료된 과정은 종료로 표시한다', () => {
  mockUseCourses.mockReturnValue({
    data: { content: [{ id: 2, title: '끝난 과정', category: 'BACKEND', status: 'CLOSED', sessionCount: 0 }], totalElements: 1 },
    loading: false,
    error: undefined,
  });

  renderPage();

  expect(screen.getByText('종료')).toBeInTheDocument();
});

test('회차가 없으면 안내 문구, 회차 조회가 실패하면 알림을 보여 준다', async () => {
  mockUseCourseDetail.mockReturnValue({ data: { id: 1, title: 'Spring Boot 입문', sessions: [] }, loading: false });
  const { unmount } = renderPage();
  await userEvent.click(screen.getByText('Spring Boot 입문'));
  expect(screen.getByText(/회차가 없습니다/)).toBeInTheDocument();
  unmount();

  mockUseCourseDetail.mockReturnValue({ data: undefined, loading: false, error: new Error('fail') });
  renderPage();
  await userEvent.click(screen.getByText('Spring Boot 입문'));
  expect(screen.getByRole('alert')).toHaveTextContent('회차를 불러오지 못했습니다.');
});

test('페이지를 넘기면 다음 페이지를 불러오고 선택을 지운다', async () => {
  mockUseCourses.mockReturnValue({
    data: { content: [{ id: 1, title: 'Spring Boot 입문', category: 'BACKEND', status: 'OPEN', sessionCount: 1 }], totalElements: 12 },
    loading: false,
    error: undefined,
  });
  renderPage();
  await userEvent.click(screen.getByText('Spring Boot 입문'));
  expect(screen.getByText('2026-12-10')).toBeInTheDocument();

  await userEvent.click(screen.getByRole('button', { name: /next page/i }));

  expect(mockUseCourses).toHaveBeenLastCalledWith({ page: 1, size: 10 });
  expect(screen.queryByText('2026-12-10')).not.toBeInTheDocument();
});

test('목록이 비면 안내 문구를 보여 준다', () => {
  mockUseCourses.mockReturnValue({ data: { content: [], totalElements: 0 }, loading: false, error: undefined });

  renderPage();

  expect(screen.getByText('등록된 과정이 없습니다.')).toBeInTheDocument();
});

test('과정을 고르면 회차가 나오고 명단·수료 버튼으로 명단 화면에 간다', async () => {
  renderPage();
  await userEvent.click(screen.getByText('Spring Boot 입문'));

  expect(mockUseCourseDetail).toHaveBeenCalledWith(1);
  expect(screen.getByText('2026-12-10')).toBeInTheDocument();
  await userEvent.click(screen.getByRole('link', { name: '명단·수료' }));

  expect(screen.getByText('명단 화면')).toBeInTheDocument();
});

test('수정 버튼은 과정 수정 화면으로 간다', async () => {
  renderPage();
  await userEvent.click(screen.getByRole('link', { name: '수정' }));

  expect(screen.getByText('수정 화면')).toBeInTheDocument();
});

test('과정 등록 버튼은 등록 화면으로 간다', async () => {
  renderPage();
  await userEvent.click(screen.getByRole('link', { name: '과정 등록' }));

  expect(screen.getByText('등록 화면')).toBeInTheDocument();
});

test('목록을 불러오지 못해도 과정 등록 버튼은 남는다', () => {
  mockUseCourses.mockReturnValue({ data: undefined, loading: false, error: new Error('fail') });

  renderPage();

  expect(screen.getByRole('alert')).toHaveTextContent('과정 목록을 불러오지 못했습니다.');
  expect(screen.getByRole('link', { name: '과정 등록' })).toBeInTheDocument();
});
