import type { ReactNode } from 'react';
import { Link as RouterLink, useParams } from 'react-router-dom';
import {
  Alert,
  Button,
  Chip,
  CircularProgress,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import { tokenStore, type SessionResponse } from '@eduhub/api-client';
import { useCourseDetail } from '../hooks/useCourseDetail';

/** 과정 상세와 회차 (FR-02). 회차 행의 신청 버튼은 shell이 renderSessionAction으로 끼운다. 데이터는 useCourseDetail만 쓴다. */
export default function CourseDetailPage({
  renderSessionAction,
}: {
  renderSessionAction?: (session: SessionResponse, reload: () => void) => ReactNode;
}) {
  const { courseId } = useParams();
  const isAdmin = tokenStore.user()?.role === 'ADMIN';
  const { data: course, error, reload } = useCourseDetail(Number(courseId));

  if (error) return <Alert severity="error">과정 정보를 불러오지 못했습니다.</Alert>;
  if (!course) return <CircularProgress />; // reload 중에도 화면을 유지해 신청 결과 문구가 사라지지 않게 한다
  const closed = course.status === 'CLOSED';
  return (
    <Stack spacing={2}>
      <Stack direction="row" spacing={2} alignItems="center">
        <Typography variant="h5">{course.title}</Typography>
        {closed && <Chip label="종료" size="small" />}
        {isAdmin && (
          <Button component={RouterLink} to={`/admin/courses/${course.id}/edit`} size="small">
            과정 수정
          </Button>
        )}
      </Stack>
      <Typography color="text.secondary">{course.description}</Typography>
      <Table>
        <TableHead>
          <TableRow>
            <TableCell>시작일</TableCell>
            <TableCell>장소</TableCell>
            <TableCell>남은 자리</TableCell>
            <TableCell />
          </TableRow>
        </TableHead>
        <TableBody>
          {course.sessions?.map((s) => (
            <TableRow key={s.id}>
              <TableCell>{s.startDate}</TableCell>
              <TableCell>{s.place}</TableCell>
              <TableCell>
                {s.remainingSeats} / {s.capacity}
              </TableCell>
              <TableCell>
                <Stack direction="row" spacing={1} alignItems="center">
                  {!closed && renderSessionAction?.(s, reload)}
                  {isAdmin && (
                    <Button component={RouterLink} to={`/admin/sessions/${s.id}/roster`} size="small">
                      명단
                    </Button>
                  )}
                </Stack>
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </Stack>
  );
}
