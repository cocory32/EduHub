import { useState, type FormEvent } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { Alert, Button, Paper, Stack, TextField, Typography } from '@mui/material';
import { messageOf, statusOf } from '@eduhub/api-client';
import { useAuth } from '../auth/AuthContext';

export default function LoginPage() {
  const { login, expired } = useAuth();
  const navigate = useNavigate();
  const state = useLocation().state as { from?: string } | null;
  const [employeeNo, setEmployeeNo] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string>();

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(undefined);
    try {
      await login(employeeNo, password);
      const from = state?.from && state.from !== '/login' ? state.from : '/courses';
      navigate(from, { replace: true }); // 원래 가려던 화면으로 (그곳이 로그인 화면이면 목록으로)
    } catch (e) {
      // 자격 증명 문구는 401일 때만. 서버 오류·네트워크 오류를 "비밀번호 틀림"으로 보이게 하지 않는다
      setError(
        statusOf(e) === 401
          ? '사번 또는 비밀번호가 올바르지 않습니다.'
          : messageOf(e, '로그인하지 못했습니다. 잠시 후 다시 시도하세요.'),
      );
    }
  };

  return (
    <Paper sx={{ p: 4, maxWidth: 400, mx: 'auto', mt: 6 }}>
      <form onSubmit={submit}>
        <Stack spacing={2}>
          <Typography variant="h5">로그인</Typography>
          {expired && <Alert severity="info">로그인이 만료되었습니다. 다시 로그인하세요.</Alert>}
          {error && <Alert severity="error">{error}</Alert>}
          <TextField label="사번" value={employeeNo} onChange={(e) => setEmployeeNo(e.target.value)} required />
          <TextField
            label="비밀번호"
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
          />
          <Button type="submit" variant="contained">
            로그인
          </Button>
        </Stack>
      </form>
    </Paper>
  );
}
