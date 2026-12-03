import axios from 'axios';
import type { CurrentUserResponse } from '@eduhub/api-client';

const TOKEN_KEY = 'eduhub.accessToken';
const USER_KEY = 'eduhub.user';

/** 토큰 보관소 (localStorage, 교재대로). 새로고침해도 로그인이 유지된다 */
export const tokenStore = {
  get: (): string | null => localStorage.getItem(TOKEN_KEY),
  user: (): CurrentUserResponse | null => {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as CurrentUserResponse;
    } catch {
      return null;
    }
  },
  save: (token: string, user: CurrentUserResponse) => {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  },
  clear: () => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  },
};

/** 로그인이 필요하다는 신호. AuthContext가 듣고 로그인 화면으로 보낸다 */
export const UNAUTHORIZED_EVENT = 'eduhub:unauthorized';

/**
 * 모든 API 호출이 쓰는 Axios 인스턴스. 생성된 *Api 클래스의 세 번째 인자로 넘긴다.
 * 앱에서 axios.create를 쓰는 유일한 곳이다 (토큰 첨부와 401 처리를 한 곳에 모으기 위해).
 */
export const http = axios.create();

http.interceptors.request.use((config) => {
  const token = tokenStore.get();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

// 토큰을 보냈는데 401이면(만료·위조) 토큰을 지우고 알린다. 403(권한 없음)은 로그아웃하지 않는다.
// 토큰 없이 받은 401(로그인 실패 등)은 "만료"가 아니므로 알리지 않는다.
http.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      // 요청에 실린 토큰이 지금 토큰과 같을 때만 정리한다. 요청 중에 새로 로그인했다면 늦게 온 옛 401이 새 토큰을 지우면 안 된다
      const sent = error.config?.headers?.Authorization;
      if (sent && sent === `Bearer ${tokenStore.get()}`) {
        tokenStore.clear();
        window.dispatchEvent(new CustomEvent(UNAUTHORIZED_EVENT));
      }
    }
    return Promise.reject(error);
  },
);

/** 오류의 HTTP 상태 코드 (HTTP 오류가 아니면 undefined). 화면이 axios를 직접 알 필요가 없도록 둔다 */
export const statusOf = (e: unknown): number | undefined => (axios.isAxiosError(e) ? e.response?.status : undefined);

/** 서버가 돌려준 오류 메시지(409 등)를 우선하고, 없으면 fallback */
export const messageOf = (e: unknown, fallback: string): string => {
  const message = axios.isAxiosError(e) ? (e.response?.data as { message?: string } | undefined)?.message : undefined;
  return message ?? fallback;
};
