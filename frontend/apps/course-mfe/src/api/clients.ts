import { AdminEnrollmentApi, AuthApi, Configuration, EnrollmentApi } from '@eduhub/api-client';
import { http } from './http';

// 인증·신청·관리자 API 인스턴스 (만드는 곳은 여기 한 곳)
const config = new Configuration({ basePath: '' });
export const authApi = new AuthApi(config, undefined, http);
export const enrollmentApi = new EnrollmentApi(config, undefined, http);
export const adminEnrollmentApi = new AdminEnrollmentApi(config, undefined, http);
