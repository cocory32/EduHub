import { AdminEnrollmentApi, AuthApi, Configuration, CourseApi, EnrollmentApi } from './generated';
import { http } from './auth';

export * from './generated';
export { http, tokenStore, UNAUTHORIZED_EVENT, statusOf, messageOf } from './auth';

// API 인스턴스 (만드는 곳은 여기 한 곳)
const config = new Configuration({ basePath: '' });
export const authApi = new AuthApi(config, undefined, http);
export const courseApi = new CourseApi(config, undefined, http);
export const enrollmentApi = new EnrollmentApi(config, undefined, http);
export const adminEnrollmentApi = new AdminEnrollmentApi(config, undefined, http);
