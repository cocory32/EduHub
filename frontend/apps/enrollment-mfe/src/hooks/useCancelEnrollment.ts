import { useRef, useState } from 'react';
import { enrollmentApi } from '../api/clients';
import { messageOf } from '../api/http';

/** 신청 취소(FR-06) 훅. 성공하면 true. 진행 중에는 다시 호출하지 않는다. */
export function useCancelEnrollment() {
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const running = useRef(false);

  const cancel = async (enrollmentId: number): Promise<boolean> => {
    if (running.current) return false;
    running.current = true;
    setBusy(true);
    setError(undefined);
    try {
      await enrollmentApi.cancel(enrollmentId);
      return true;
    } catch (e) {
      setError(messageOf(e, '취소하지 못했습니다.'));
      return false;
    } finally {
      running.current = false;
      setBusy(false);
    }
  };

  return { cancel, error, busy };
}
