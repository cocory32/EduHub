import { Component, Suspense, type ErrorInfo, type ReactNode } from 'react';
import { Alert, Button, CircularProgress } from '@mui/material';

/** remote 로딩 실패(서버 꺼짐 등)를 그 자리의 안내로 가둔다. 나머지 화면은 계속 동작한다 */
class RemoteBoundary extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('remote 화면을 불러오지 못했습니다', error, info.componentStack);
  }

  render() {
    if (this.state.failed) {
      // 실패한 remote 로딩은 React.lazy가 기억하므로, 다시 불러오려면 페이지를 새로고침해야 한다
      return (
        <Alert
          severity="error"
          action={
            <Button color="inherit" size="small" onClick={() => window.location.reload()}>
              새로고침
            </Button>
          }
        >
          이 화면을 불러오지 못했습니다. 잠시 후 새로고침해 주세요.
        </Alert>
      );
    }
    return this.props.children;
  }
}

/** remote 화면 하나를 감싼다. remote마다 따로 감싸야 하나가 죽어도 다른 화면은 보인다 */
export function Remote({ children }: { children: ReactNode }) {
  return (
    <RemoteBoundary>
      <Suspense fallback={<CircularProgress aria-label="불러오는 중" />}>{children}</Suspense>
    </RemoteBoundary>
  );
}
