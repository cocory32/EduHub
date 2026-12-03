import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import {
  authApi,
  tokenStore,
  UNAUTHORIZED_EVENT,
  type CurrentUserResponse,
} from '@eduhub/api-client';

interface AuthState {
  user: CurrentUserResponse | null;
  /** 토큰이 만료·위조되어 로그아웃된 경우 true (로그인 화면에 안내를 띄운다) */
  expired: boolean;
  login: (employeeNo: string, password: string) => Promise<void>;
  logout: () => void;
}
const AuthContext = createContext<AuthState | null>(null);

/** 로그인 상태는 이 한 곳에서 관리한다 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const navigate = useNavigate();
  const path = useRef('');
  path.current = useLocation().pathname; // 401 처리에서 지금 화면을 알기 위해
  const [user, setUser] = useState<CurrentUserResponse | null>(tokenStore.user());
  const [expired, setExpired] = useState(false);

  const login = useCallback(async (employeeNo: string, password: string) => {
    const { data } = await authApi.login({ employeeNo, password });
    if (!data.accessToken || !data.user) throw new Error('잘못된 로그인 응답');
    tokenStore.save(data.accessToken, data.user);
    setExpired(false);
    setUser(data.user);
  }, []);

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
    setExpired(false);
    navigate('/login');
  }, [navigate]);

  // 어느 화면에서든 401이 나면 http가 이벤트를 보낸다 → 로그인 화면으로
  useEffect(() => {
    const onUnauthorized = () => {
      // 만료 안내가 남도록 expired를 상태로 둔다 (RequireAuth가 먼저 옮겨도 안내가 사라지지 않게)
      setExpired(true);
      setUser(null);
      // 이미 로그인 화면이면 다시 보내지 않는다. 401이 여러 번 오면 "원래 가려던 곳"이 /login으로 덮여
      // 로그인에 성공해도 로그인 화면에 머무는 문제가 있었다
      if (path.current !== '/login') navigate('/login', { replace: true, state: { from: path.current } });
    };
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
  }, [navigate]);

  // 새로고침 후에도 토큰이 아직 유효한지 서버에 확인 (만료됐으면 401 → 위 이벤트)
  useEffect(() => {
    if (tokenStore.get()) {
      authApi
        .me()
        .then((r) => {
          // remote는 tokenStore.user()를 읽으므로 localStorage도 서버 기준으로 맞춘다 (권한 변경 시 화면 불일치 방지)
          const token = tokenStore.get();
          if (token) tokenStore.save(token, r.data);
          setUser(r.data);
        })
        .catch(() => undefined);
    }
  }, []);

  return <AuthContext.Provider value={{ user, expired, login, logout }}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('AuthProvider 안에서만 쓸 수 있습니다.');
  return ctx;
}
