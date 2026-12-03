import { Link as RouterLink, Navigate, Route, Routes } from 'react-router-dom';
import { AppBar, Button, Container, Toolbar, Typography } from '@mui/material';
import { useAuth } from './auth/AuthContext';
import { RequireAuth } from './auth/RequireAuth';
import LoginPage from './auth/LoginPage';
import { CourseListPage } from './pages/CourseListPage';
import CourseDetailPage from './pages/CourseDetailPage';
import CourseFormPage from './pages/CourseFormPage';
import AdminCoursesPage from './pages/AdminCoursesPage';
import MyEnrollmentsPage from './enrollment/MyEnrollmentsPage';
import RosterPage from './enrollment/RosterPage';

/** 상단 바와 라우팅. 로그인·관리자 확인은 RequireAuth로 */
export default function App() {
  const { user, logout } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  return (
    <>
      <AppBar position="static">
        <Toolbar sx={{ gap: 1 }}>
          <Typography variant="h6" sx={{ flexGrow: 1 }}>
            EduHub
          </Typography>
          <Button color="inherit" component={RouterLink} to="/courses">
            교육과정
          </Button>
          {user && (
            <Button color="inherit" component={RouterLink} to="/my/enrollments">
              내 신청 내역
            </Button>
          )}
          {isAdmin && (
            <Button color="inherit" component={RouterLink} to="/admin/courses">
              과정 관리
            </Button>
          )}
          {user ? (
            <>
              <Typography variant="body2">
                {user.name}
                {isAdmin ? ' (관리자)' : ''}
              </Typography>
              <Button color="inherit" onClick={logout}>
                로그아웃
              </Button>
            </>
          ) : (
            <Button color="inherit" component={RouterLink} to="/login">
              로그인
            </Button>
          )}
        </Toolbar>
      </AppBar>
      <Container sx={{ mt: 3, mb: 4 }}>
        <Routes>
          <Route path="/" element={<Navigate to="/courses" replace />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/courses" element={<CourseListPage />} />
          <Route path="/courses/:courseId" element={<CourseDetailPage />} />
          <Route
            path="/my/enrollments"
            element={
              <RequireAuth>
                <MyEnrollmentsPage />
              </RequireAuth>
            }
          />
          <Route
            path="/admin/courses"
            element={
              <RequireAuth admin>
                <AdminCoursesPage />
              </RequireAuth>
            }
          />
          <Route
            path="/admin/courses/new"
            element={
              <RequireAuth admin>
                <CourseFormPage />
              </RequireAuth>
            }
          />
          <Route
            path="/admin/courses/:courseId/edit"
            element={
              <RequireAuth admin>
                <CourseFormPage />
              </RequireAuth>
            }
          />
          <Route
            path="/admin/sessions/:sessionId/roster"
            element={
              <RequireAuth admin>
                <RosterPage />
              </RequireAuth>
            }
          />
        </Routes>
      </Container>
    </>
  );
}
