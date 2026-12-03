import { Configuration, CourseApi } from '@eduhub/api-client';
import { http } from './http';

// 생성된 클라이언트의 인스턴스는 여기 한 곳에서만 만든다
// basePath '': 개발 서버 프록시(vite.config.ts)가 /api를 백엔드로 넘긴다. http는 토큰을 붙이는 인스턴스
export const courseApi = new CourseApi(new Configuration({ basePath: '' }), undefined, http);
