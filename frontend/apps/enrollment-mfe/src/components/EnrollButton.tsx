import { Link as RouterLink } from 'react-router-dom';
import { Alert, Button, Stack } from '@mui/material';
import { tokenStore } from '@eduhub/api-client';
import { useEnroll } from '../hooks/useEnroll';

/** 신청 버튼 (FR-04·05). 과정 상세의 회차 행에 들어간다. 신청에 성공하면 onEnrolled로 알린다(남은 자리 갱신용). */
export default function EnrollButton({ sessionId, onEnrolled }: { sessionId: number; onEnrolled?: () => void }) {
  // 렌더 시점에 한 번 읽는다(구독 없음). shell은 로그인·로그아웃·401 때 화면을 이동시켜 이 버튼을 다시 마운트한다는 가정.
  const user = tokenStore.user();
  const { enroll, result, error, busy } = useEnroll(sessionId);

  // 로그인하지 않았으면 신청 대신 로그인으로 (화면 안내일 뿐, 최종 판단은 백엔드가 401로 한다)
  if (!user) {
    return (
      <Button component={RouterLink} to="/login" size="small">
        로그인 후 신청
      </Button>
    );
  }
  if (result) {
    return result.status === 'CONFIRMED' ? (
      <Alert severity="success">신청이 확정되었습니다.</Alert>
    ) : (
      <Alert severity="info">대기 {result.waitingNumber}번으로 등록되었습니다.</Alert>
    );
  }

  const onClick = async () => {
    if (await enroll()) onEnrolled?.();
  };

  return (
    <Stack direction="row" spacing={1} alignItems="center">
      <Button variant="contained" size="small" disabled={busy} onClick={onClick}>
        신청
      </Button>
      {error && <Alert severity="warning">{error}</Alert>}
    </Stack>
  );
}
