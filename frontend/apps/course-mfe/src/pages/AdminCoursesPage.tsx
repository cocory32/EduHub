import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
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
  TablePagination,
  TableRow,
  Typography,
} from '@mui/material';
import { useCourses } from '../hooks/useCourses';
import { useCourseDetail } from '../hooks/useCourseDetail';

const PAGE_SIZE = 10;

/** 과정 관리 화면 (관리자). 과정을 고르면 회차와 회차별 명단(FR-08)으로 가는 버튼을 보여 준다. */
export default function AdminCoursesPage() {
  const [page, setPage] = useState(0);
  const [selectedId, setSelectedId] = useState<number>();
  const { data, loading, error } = useCourses({ page, size: PAGE_SIZE });

  return (
    <Stack spacing={2}>
      <Stack direction="row" alignItems="center" justifyContent="space-between">
        <Typography variant="h5">과정 관리</Typography>
        <Button variant="contained" component={RouterLink} to="/admin/courses/new">
          과정 등록
        </Button>
      </Stack>
      {error ? (
        <Alert severity="error">과정 목록을 불러오지 못했습니다.</Alert>
      ) : loading ? (
        <CircularProgress />
      ) : (
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>과정명</TableCell>
              <TableCell>분류</TableCell>
              <TableCell>상태</TableCell>
              <TableCell>회차 수</TableCell>
              <TableCell />
            </TableRow>
          </TableHead>
          <TableBody>
            {data?.content?.map((c) => (
              <TableRow
                key={c.id}
                hover
                selected={c.id === selectedId}
                sx={{ cursor: 'pointer' }}
                tabIndex={0}
                aria-selected={c.id === selectedId}
                onClick={() => setSelectedId(c.id)}
                onKeyDown={(e) => {
                  // 키보드로도 과정을 고를 수 있게 (수정 버튼에서 누른 키는 제외)
                  if (e.target === e.currentTarget && (e.key === 'Enter' || e.key === ' ')) {
                    e.preventDefault();
                    setSelectedId(c.id);
                  }
                }}
              >
                <TableCell>{c.title}</TableCell>
                <TableCell>{c.category}</TableCell>
                <TableCell>{c.status === 'CLOSED' ? '종료' : '운영중'}</TableCell>
                <TableCell>{c.sessionCount}</TableCell>
                <TableCell align="right">
                  <Button
                    size="small"
                    component={RouterLink}
                    to={`/admin/courses/${c.id}/edit`}
                    onClick={(e) => e.stopPropagation()}
                  >
                    수정
                  </Button>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
      {!error && !loading && !data?.content?.length && (
        <Typography color="text.secondary">등록된 과정이 없습니다.</Typography>
      )}
      <TablePagination
        component="div"
        count={data?.totalElements ?? 0}
        page={page}
        rowsPerPage={PAGE_SIZE}
        rowsPerPageOptions={[PAGE_SIZE]}
        onPageChange={(_, p) => {
          setPage(p);
          setSelectedId(undefined);
        }}
      />
      {selectedId === undefined ? (
        <Typography color="text.secondary">과정을 고르면 회차와 명단 버튼이 나옵니다.</Typography>
      ) : (
        <SessionPanel courseId={selectedId} />
      )}
    </Stack>
  );
}

/** 고른 과정의 회차 목록. 회차마다 명단 화면으로 간다. */
function SessionPanel({ courseId }: { courseId: number }) {
  const { data, loading, error } = useCourseDetail(courseId);

  if (loading) return <CircularProgress />;
  if (error || !data) return <Alert severity="error">회차를 불러오지 못했습니다.</Alert>;

  return (
    <Stack spacing={1}>
      <Stack direction="row" spacing={1} alignItems="center">
        <Typography variant="h6">{data.title} 회차</Typography>
        {data.status === 'CLOSED' && <Chip label="종료" size="small" />}
      </Stack>
      {data.sessions?.length ? (
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>시작일</TableCell>
              <TableCell>장소</TableCell>
              <TableCell>남은 자리</TableCell>
              <TableCell />
            </TableRow>
          </TableHead>
          <TableBody>
            {data.sessions.map((s) => (
              <TableRow key={s.id}>
                <TableCell>{s.startDate}</TableCell>
                <TableCell>{s.place}</TableCell>
                <TableCell>
                  {s.remainingSeats} / {s.capacity}
                </TableCell>
                <TableCell align="right">
                  <Button size="small" component={RouterLink} to={`/admin/sessions/${s.id}/roster`}>
                    명단·수료
                  </Button>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      ) : (
        <Typography color="text.secondary">회차가 없습니다. 과정 수정에서 회차를 추가하세요.</Typography>
      )}
    </Stack>
  );
}
