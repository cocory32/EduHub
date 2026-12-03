import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { tokenStore } from '@eduhub/api-client';
import { useCourseDetail } from '../hooks/useCourseDetail';
import CourseDetailPage from './CourseDetailPage';

jest.mock('../hooks/useCourseDetail');
const mockUseCourseDetail = useCourseDetail as jest.Mock;

const reload = jest.fn();
const sessions = [
  { id: 7, startDate: '2026-12-10', place: '본사 2층', capacity: 10, remainingSeats: 4 },
  { id: 8, startDate: '2027-01-10', place: '본사 3층', capacity: 10, remainingSeats: 0 },
];

const givenCourse = (status: 'OPEN' | 'CLOSED') =>
  mockUseCourseDetail.mockReturnValue({
    data: { id: 1, title: 'Spring Boot 입문', status, sessions },
    loading: false,
    error: undefined,
    reload,
  });

const renderPage = (renderSessionAction?: jest.Mock) =>
  render(
    <MemoryRouter initialEntries={['/courses/1']}>
      <Routes>
        <Route path="/courses/:courseId" element={<CourseDetailPage renderSessionAction={renderSessionAction} />} />
      </Routes>
    </MemoryRouter>,
  );

beforeEach(() => tokenStore.clear());
afterEach(() => {
  jest.clearAllMocks();
  tokenStore.clear();
});

describe('CourseDetailPage 슬롯', () => {
  it('열린 과정이면 회차마다 renderSessionAction을 (session, reload)로 호출해 결과를 그린다', () => {
    givenCourse('OPEN');
    const action = jest.fn((s: { id: number }) => <button>신청-{s.id}</button>);
    renderPage(action);

    expect(action).toHaveBeenCalledWith(sessions[0], reload);
    expect(action).toHaveBeenCalledWith(sessions[1], reload);
    expect(screen.getByText('신청-7')).toBeInTheDocument();
    expect(screen.getByText('신청-8')).toBeInTheDocument();
  });

  it('종료된 과정이면 renderSessionAction을 부르지 않는다', () => {
    givenCourse('CLOSED');
    const action = jest.fn(() => <button>신청</button>);
    renderPage(action);

    expect(action).not.toHaveBeenCalled();
    expect(screen.queryByText('신청')).not.toBeInTheDocument();
  });

  it('슬롯이 없어도 그려진다', () => {
    givenCourse('OPEN');
    renderPage();
    expect(screen.getByText('Spring Boot 입문')).toBeInTheDocument();
  });

  it('로그인하지 않았거나 일반 사용자면 과정 수정과 명단이 보이지 않는다', () => {
    givenCourse('OPEN');
    const first = renderPage();
    expect(screen.queryByText('과정 수정')).not.toBeInTheDocument();
    expect(screen.queryByText('명단')).not.toBeInTheDocument();
    first.unmount();

    tokenStore.save('t', { id: 2, name: '직원', role: 'EMPLOYEE' } as never);
    renderPage();
    expect(screen.queryByText('과정 수정')).not.toBeInTheDocument();
    expect(screen.queryByText('명단')).not.toBeInTheDocument();
  });

  it('관리자에게는 과정 수정과 회차별 명단이 보인다', () => {
    givenCourse('OPEN');
    tokenStore.save('t', { id: 1, name: '관리자', role: 'ADMIN' } as never);
    renderPage();
    expect(screen.getByText('과정 수정')).toBeInTheDocument();
    expect(screen.getAllByText('명단')).toHaveLength(2);
  });
});
