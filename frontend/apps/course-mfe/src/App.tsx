import { Navigate, Route, Routes } from 'react-router-dom';
import { Container } from '@mui/material';
import { CourseListPage } from './pages/CourseListPage';
import CourseDetailPage from './pages/CourseDetailPage';
import CourseFormPage from './pages/CourseFormPage';
import AdminCoursesPage from './pages/AdminCoursesPage';

/** 단독 실행용: 과정 화면만 있다. 로그인·신청 버튼은 shell과 enrollment-mfe의 몫이다 */
export default function App() {
  return (
    <Container sx={{ mt: 3, mb: 4 }}>
      <Routes>
        <Route path="/" element={<Navigate to="/courses" replace />} />
        <Route path="/courses" element={<CourseListPage />} />
        <Route path="/courses/:courseId" element={<CourseDetailPage />} />
        <Route path="/admin/courses" element={<AdminCoursesPage />} />
        <Route path="/admin/courses/new" element={<CourseFormPage />} />
        <Route path="/admin/courses/:courseId/edit" element={<CourseFormPage />} />
      </Routes>
    </Container>
  );
}
