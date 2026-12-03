import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useCourses } from '../hooks/useCourses';
import { CourseListPage } from './CourseListPage';

// 화면 테스트는 훅을 mock한다. API 호출 방식은 useCourses.test.ts가 따로 검증한다
jest.mock('../hooks/useCourses');
const mockUseCourses = useCourses as jest.Mock;

// useNavigate를 쓰므로 MemoryRouter로 감싼다
const renderPage = () =>
  render(
    <MemoryRouter initialEntries={['/courses']}>
      <Routes>
        <Route path="/courses" element={<CourseListPage />} />
        <Route path="/courses/:courseId" element={<p>상세 화면</p>} />
      </Routes>
    </MemoryRouter>,
  );

const oneCourse = () =>
  mockUseCourses.mockReturnValue({
    data: {
      content: [{ id: 1, title: 'Spring Boot 입문', category: 'BACKEND', status: 'OPEN', sessionCount: 2 }],
      page: 0,
      size: 10,
      totalElements: 1,
    },
    loading: false,
    error: undefined,
  });

test('과정 목록을 표로 보여 준다', () => {
  oneCourse();

  renderPage();

  expect(screen.getByText('Spring Boot 입문')).toBeInTheDocument();
  expect(screen.getByText('BACKEND')).toBeInTheDocument();
});

test('행을 누르면 과정 상세로 이동한다', async () => {
  oneCourse();

  renderPage();
  await userEvent.click(screen.getByText('Spring Boot 입문'));

  expect(screen.getByText('상세 화면')).toBeInTheDocument();
});

test('불러오기에 실패하면 에러 메시지를 보여 준다', () => {
  mockUseCourses.mockReturnValue({ data: undefined, loading: false, error: new Error('fail') });

  renderPage();

  expect(screen.getByRole('alert')).toHaveTextContent('과정 목록을 불러오지 못했습니다.');
});
