import { useState } from 'react';
import { useParams } from 'react-router-dom';
import {
  Alert,
  Button,
  Checkbox,
  Chip,
  CircularProgress,
  List,
  ListItem,
  ListItemText,
  Stack,
  Typography,
} from '@mui/material';
import type { RosterEntryResponse } from '@eduhub/api-client';
import { statusOf } from '@eduhub/api-client';
import { useCompleteRoster } from '../hooks/useCompleteRoster';
import { useRoster } from '../hooks/useRoster';

// 사번·이름은 null일 수 있다 (백엔드 FR-08)
const nameOf = (r: RosterEntryResponse) => r.name ?? `사원 ${r.employeeId}`;
const label = (r: RosterEntryResponse) => `${nameOf(r)} (${r.employeeNo ?? '사번 없음'})`;

/** 회차 명단과 수료 처리 (FR-08, 관리자) */
export default function RosterPage() {
  const sessionId = Number(useParams().sessionId);
  const { data: roster, error: loadError, reload } = useRoster(sessionId);
  const { complete: completeRoster, result, error: actionError, busy } = useCompleteRoster(sessionId);
  const [checked, setChecked] = useState<number[]>([]);

  const toggle = (id: number) => setChecked((c) => (c.includes(id) ? c.filter((x) => x !== id) : [...c, id]));
  const complete = async () => {
    if (await completeRoster(checked)) {
      setChecked([]);
      reload();
    }
  };

  if (!roster) {
    if (!loadError) return <CircularProgress />;
    return (
      <Alert severity="error">
        {statusOf(loadError) === 403 ? '관리자만 볼 수 있습니다.' : '명단을 불러오지 못했습니다.'}
      </Alert>
    );
  }
  const confirmed = roster.confirmed ?? [];
  const waiting = roster.waiting ?? [];
  const failed = result?.failed ?? [];
  // 처리하지 못한 사원은 명단에서 이름을 찾아 보여 준다 (없으면 ID)
  const failedName = (employeeId?: number) => {
    const found = [...confirmed, ...waiting].find((r) => r.employeeId === employeeId);
    return found ? nameOf(found) : `사원 ${employeeId}`;
  };
  return (
    <Stack spacing={2}>
      <Typography variant="h5">
        {roster.courseTitle} · {roster.startDate} 명단
      </Typography>
      {actionError && <Alert severity="error">{actionError}</Alert>}
      {result && (
        <Alert severity={failed.length ? 'warning' : 'success'}>
          {result.completed?.length ?? 0}명을 수료 처리했습니다.
          {failed.map((f) => (
            <div key={f.employeeId}>
              처리하지 않음: {failedName(f.employeeId)} ({f.reason})
            </div>
          ))}
        </Alert>
      )}
      <Typography variant="h6">
        확정 {confirmed.length}명 / 정원 {roster.capacity}
      </Typography>
      <List dense>
        {confirmed.map((r) => (
          <ListItem key={r.enrollmentId} disablePadding>
            <Checkbox
              checked={checked.includes(r.employeeId!)}
              onChange={() => toggle(r.employeeId!)}
              disabled={r.status === 'COMPLETED'}
              inputProps={{ 'aria-label': `${nameOf(r)} 선택` }}
            />
            <ListItemText primary={label(r)} />
            {r.status === 'COMPLETED' && <Chip size="small" label="수료" />}
          </ListItem>
        ))}
      </List>
      <Typography variant="h6">대기 {waiting.length}명</Typography>
      <List dense>
        {waiting.map((r) => (
          <ListItem key={r.enrollmentId}>
            <ListItemText primary={`대기 ${r.waitingNumber}번 · ${label(r)}`} />
          </ListItem>
        ))}
      </List>
      <Button
        variant="contained"
        disabled={checked.length === 0 || busy}
        onClick={complete}
        sx={{ alignSelf: 'flex-start' }}
      >
        선택한 {checked.length}명 수료 처리
      </Button>
    </Stack>
  );
}
