import { Route, Routes } from 'react-router-dom';
import MyEnrollmentsPage from './pages/MyEnrollmentsPage';
import RosterPage from './pages/RosterPage';

// 단독 실행용 라우트 (shell에서는 shell의 라우트가 화면을 붙인다)
export default function App() {
  return (
    <Routes>
      <Route path="/my/enrollments" element={<MyEnrollmentsPage />} />
      <Route path="/admin/sessions/:sessionId/roster" element={<RosterPage />} />
    </Routes>
  );
}
