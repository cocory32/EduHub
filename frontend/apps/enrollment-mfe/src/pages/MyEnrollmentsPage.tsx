import { useState } from 'react';
import {
  Alert,
  Button,
  Chip,
  CircularProgress,
  MenuItem,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import type { GetMyEnrollmentsStatusEnum } from '@eduhub/api-client';
import { useCancelEnrollment } from '../hooks/useCancelEnrollment';
import { useMyEnrollments } from '../hooks/useMyEnrollments';

const LABEL: Record<string, string> = {
  CONFIRMED: '확정',
  WAITING: '대기',
  CANCELED: '취소',
  COMPLETED: '수료',
};

/** 내 신청 내역(FR-07, 상태별)과 취소(FR-06) */
export default function MyEnrollmentsPage() {
  const [status, setStatus] = useState<GetMyEnrollmentsStatusEnum | ''>('');
  const { data: rows, error, reload } = useMyEnrollments(status || undefined);
  const { cancel: cancelEnrollment, error: cancelError, busy } = useCancelEnrollment();

  const cancel = async (id: number) => {
    if (!window.confirm('신청을 취소할까요? 대기 1순위가 있으면 자동으로 확정됩니다.')) return;
    if (await cancelEnrollment(id)) reload(); // 대기자 자동 확정은 서버가 하므로 목록을 다시 불러온다
  };

  if (error) return <Alert severity="error">신청 내역을 불러오지 못했습니다.</Alert>;
  if (!rows) return <CircularProgress />;
  return (
    <Stack spacing={2}>
      <Typography variant="h5">내 신청 내역</Typography>
      <TextField
        select
        label="상태"
        value={status}
        onChange={(e) => setStatus(e.target.value as GetMyEnrollmentsStatusEnum | '')}
        sx={{ width: 160 }}
      >
        <MenuItem value="">전체</MenuItem>
        {Object.entries(LABEL).map(([value, label]) => (
          <MenuItem key={value} value={value}>
            {label}
          </MenuItem>
        ))}
      </TextField>
      {cancelError && <Alert severity="error">{cancelError}</Alert>}
      {rows.length === 0 && <Alert severity="info">신청한 과정이 없습니다.</Alert>}
      <Table>
        <TableHead>
          <TableRow>
            <TableCell>과정</TableCell>
            <TableCell>시작일</TableCell>
            <TableCell>장소</TableCell>
            <TableCell>상태</TableCell>
            <TableCell />
          </TableRow>
        </TableHead>
        <TableBody>
          {rows.map((r) => (
            <TableRow key={r.enrollmentId}>
              <TableCell>{r.courseTitle}</TableCell>
              <TableCell>{r.startDate}</TableCell>
              <TableCell>{r.place}</TableCell>
              <TableCell>
                <Chip
                  size="small"
                  label={r.status === 'WAITING' ? `대기 ${r.waitingNumber}번` : (LABEL[r.status ?? ''] ?? r.status)}
                />
              </TableCell>
              <TableCell>
                {(r.status === 'CONFIRMED' || r.status === 'WAITING') && (
                  <Button size="small" color="error" disabled={busy} onClick={() => cancel(r.enrollmentId!)}>
                    취소
                  </Button>
                )}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </Stack>
  );
}
