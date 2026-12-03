import { useRef, useState } from 'react';
import type { CourseRequest, SessionRequest } from '@eduhub/api-client';
import { courseApi } from '../api/courseApi';
import { messageOf } from '@eduhub/api-client';

/**
 * 과정 변경(FR-03) 훅: 등록·수정·회차 추가·종료. 성공하면 true(등록은 새 과정 id).
 * 진행 중에는 다른 변경을 시작하지 않는다. 실패 메시지는 서버가 준 사유(409 등)를 그대로 쓴다.
 */
export function useCourseMutations() {
  const [message, setMessage] = useState<string>();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const running = useRef(false);

  const run = async <T>(action: () => Promise<T>, done: string): Promise<T | undefined> => {
    if (running.current) return undefined;
    running.current = true;
    setBusy(true);
    setError(undefined);
    setMessage(undefined);
    try {
      const value = await action();
      setMessage(done);
      return value;
    } catch (e) {
      setError(messageOf(e, '저장하지 못했습니다.'));
      return undefined;
    } finally {
      running.current = false;
      setBusy(false);
    }
  };

  return {
    message,
    error,
    busy,
    /** 등록. 성공하면 새 과정 id */
    create: (request: CourseRequest) => run(async () => (await courseApi.createCourse(request)).data.id, '등록했습니다.'),
    update: (id: number, request: CourseRequest) => run(() => courseApi.updateCourse(id, request), '저장했습니다.'),
    addSession: (id: number, request: SessionRequest) =>
      run(() => courseApi.addSession(id, request), '회차를 추가했습니다.'),
    close: (id: number) => run(() => courseApi.closeCourse(id), '과정을 종료했습니다.'),
  };
}
