import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import App from './App';
import { AuthProvider } from './auth/AuthContext';

// enrollment-mfe(3002)가 꺼진 상황: 신청 버튼 모듈을 불러오면 실패한다
jest.mock(
  'courseMfe/CourseDetailPage',
  () => ({
    __esModule: true,
    default: ({ renderSessionAction }: { renderSessionAction?: (s: { id: number }, reload: () => void) => unknown }) => (
      <div>
        <p>과정 상세</p>
        {renderSessionAction?.({ id: 7 }, () => undefined) as never}
      </div>
    ),
  }),
  { virtual: true },
);
jest.mock(
  'enrollmentMfe/EnrollButton',
  () => {
    throw new Error('remoteEntry.js 로딩 실패');
  },
  { virtual: true },
);

beforeEach(() => jest.spyOn(console, 'error').mockImplementation(() => undefined));
afterEach(() => jest.restoreAllMocks());

test('신청 버튼 remote가 실패해도 상세 화면은 보이고, 그 자리에만 안내가 나온다', async () => {
  render(
    <MemoryRouter initialEntries={['/courses/1']}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );

  expect(await screen.findByText(/이 화면을 불러오지 못했습니다/)).toBeInTheDocument();
  expect(screen.getByText('과정 상세')).toBeInTheDocument();
});
