import { useRef, useState } from 'react';
import type { EnrollmentResponse } from '@eduhub/api-client';
import { enrollmentApi } from '../api/clients';
import { messageOf } from '../api/http';

/** 수강 신청(FR-04·05) 훅. 진행 중에는 다시 호출하지 않는다. 오류는 서버가 준 메시지(409 사유 등)를 그대로 돌려준다. */
export function useEnroll(sessionId: number) {
  const [result, setResult] = useState<EnrollmentResponse>();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const running = useRef(false); // state는 다음 렌더에야 바뀌므로, 빠른 중복 클릭은 ref로 막는다

  const enroll = async () => {
    if (running.current) return;
    running.current = true;
    setBusy(true);
    setError(undefined);
    try {
      const response = await enrollmentApi.enroll(sessionId);
      setResult(response.data);
      return response.data;
    } catch (e) {
      setError(messageOf(e, '신청하지 못했습니다.'));
    } finally {
      running.current = false;
      setBusy(false);
    }
  };

  return { enroll, result, error, busy };
}
