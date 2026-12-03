import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from './App';
import { AuthProvider } from './auth/AuthContext';

// remote 모듈은 실제 서버가 없으므로 가짜로 대신한다 (virtual: 실제 파일이 없는 모듈 이름).
// remote가 꺼진 경우는 App.remoteDown.test.tsx (App의 lazy가 모듈 수준이라 파일을 나눈다)
const mockReload = jest.fn();

jest.mock(
  'courseMfe/CourseDetailPage',
  () => ({
    __esModule: true,
    default: ({ renderSessionAction }: { renderSessionAction?: (s: { id: number }, reload: () => void) => unknown }) => (
      <div>
        <p>과정 상세</p>
        {renderSessionAction?.({ id: 7 }, mockReload) as never}
      </div>
    ),
  }),
  { virtual: true },
);
jest.mock(
  'enrollmentMfe/EnrollButton',
  () => ({
    __esModule: true,
    default: ({ sessionId, onEnrolled }: { sessionId: number; onEnrolled?: () => void }) => (
      <button onClick={onEnrolled}>{`신청 ${sessionId}`}</button>
    ),
  }),
  { virtual: true },
);

test('상세 화면(course-mfe)의 회차 자리에 신청 버튼(enrollment-mfe)을 넣고, 신청하면 상세를 다시 불러온다', async () => {
  render(
    <MemoryRouter initialEntries={['/courses/1']}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );

  await userEvent.click(await screen.findByRole('button', { name: '신청 7' }));
  expect(screen.getByText('과정 상세')).toBeInTheDocument();
  expect(mockReload).toHaveBeenCalledTimes(1);
});
