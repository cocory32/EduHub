import { useEffect, useState, type FormEvent } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Alert, Button, CircularProgress, Divider, Stack, TextField, Typography } from '@mui/material';
import type { CourseRequest } from '@eduhub/api-client';
import { useCourseDetail } from '../hooks/useCourseDetail';
import { useCourseMutations } from '../hooks/useCourseMutations';

const empty: CourseRequest = { title: '', category: '', description: '' };

/** 과정 등록·수정, 회차 추가, 과정 종료 (FR-03, 관리자). 조회는 useCourseDetail, 변경은 useCourseMutations. */
export default function CourseFormPage() {
  const { courseId } = useParams(); // 없으면 등록, 있으면 수정
  const id = courseId ? Number(courseId) : undefined;
  const navigate = useNavigate();
  const { data: course, loading, error: loadError, reload } = useCourseDetail(id);
  const mutations = useCourseMutations();
  const { message, error, busy } = mutations;
  const [form, setForm] = useState<CourseRequest>(empty);
  const [session, setSession] = useState({ startDate: '', place: '', capacity: 10 });

  // 불러온 과정 정보를 입력칸에 채운다
  useEffect(() => {
    if (course) {
      setForm({ title: course.title ?? '', category: course.category ?? '', description: course.description ?? '' });
    }
  }, [course]);

  const save = async (e: FormEvent) => {
    e.preventDefault();
    if (!id) {
      const newId = await mutations.create(form);
      // 등록 후 회차를 추가할 수 있게 수정 화면으로
      if (newId !== undefined) navigate(`/admin/courses/${newId}/edit`, { replace: true });
    } else if (await mutations.update(id, form)) {
      reload();
    }
  };

  const addSession = async (e: FormEvent) => {
    e.preventDefault();
    if (await mutations.addSession(id!, session)) reload();
  };

  const close = async () => {
    if (!window.confirm('과정을 종료할까요? 종료하면 수정·회차 추가·신청을 할 수 없습니다.')) return;
    if (await mutations.close(id!)) reload();
  };

  if (id && loadError && !course) return <Alert severity="error">과정 정보를 불러오지 못했습니다.</Alert>;
  if (id && !course && loading) return <CircularProgress />;
  const closed = course?.status === 'CLOSED';
  const sessions = course?.sessions ?? [];
  return (
    <Stack spacing={2} sx={{ maxWidth: 640 }}>
      <Typography variant="h5">{id ? '과정 수정' : '과정 등록'}</Typography>
      {message && <Alert severity="success">{message}</Alert>}
      {error && <Alert severity="error">{error}</Alert>}
      {closed && <Alert severity="info">종료된 과정입니다.</Alert>}
      <form onSubmit={save}>
        <Stack spacing={2}>
          <TextField
            label="과정명"
            value={form.title}
            onChange={(e) => setForm({ ...form, title: e.target.value })}
            required
            disabled={closed}
          />
          <TextField
            label="분류"
            value={form.category}
            onChange={(e) => setForm({ ...form, category: e.target.value })}
            required
            disabled={closed}
          />
          <TextField
            label="설명"
            value={form.description}
            onChange={(e) => setForm({ ...form, description: e.target.value })}
            multiline
            minRows={2}
            disabled={closed}
          />
          <Button type="submit" variant="contained" disabled={closed || busy}>
            {id ? '저장' : '등록'}
          </Button>
        </Stack>
      </form>

      {id && course && (
        <>
          <Divider />
          <Typography variant="h6">회차 ({sessions.length}개)</Typography>
          {sessions.map((s) => (
            <Typography key={s.id}>
              {s.startDate} · {s.place} · 정원 {s.capacity}
            </Typography>
          ))}
          {!closed && (
            <form onSubmit={addSession}>
              <Stack direction="row" spacing={1}>
                <TextField
                  label="시작일"
                  type="date"
                  value={session.startDate}
                  onChange={(e) => setSession({ ...session, startDate: e.target.value })}
                  required
                  slotProps={{ inputLabel: { shrink: true } }}
                />
                <TextField
                  label="장소"
                  value={session.place}
                  onChange={(e) => setSession({ ...session, place: e.target.value })}
                  required
                />
                <TextField
                  label="정원"
                  type="number"
                  value={session.capacity}
                  onChange={(e) => setSession({ ...session, capacity: Number(e.target.value) })}
                  required
                  slotProps={{ htmlInput: { min: 1 } }}
                />
                <Button type="submit" disabled={busy}>
                  회차 추가
                </Button>
              </Stack>
            </form>
          )}
          <Divider />
          <Button color="error" onClick={close} disabled={closed || busy} sx={{ alignSelf: 'flex-start' }}>
            과정 종료
          </Button>
        </>
      )}
    </Stack>
  );
}
