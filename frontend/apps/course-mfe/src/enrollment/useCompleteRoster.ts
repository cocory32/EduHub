import { useRef, useState } from 'react';
import type { CompletionResult } from '@eduhub/api-client';
import { adminEnrollmentApi } from '../api/clients';
import { messageOf } from '../api/http';

/** 수료 처리(FR-08) 훅. 성공하면 결과를 돌려준다. 진행 중에는 다시 호출하지 않는다. */
export function useCompleteRoster(sessionId: number) {
  const [result, setResult] = useState<CompletionResult>();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const running = useRef(false);

  const complete = async (employeeIds: number[]): Promise<CompletionResult | undefined> => {
    if (running.current) return undefined;
    running.current = true;
    setBusy(true);
    setError(undefined);
    try {
      const response = await adminEnrollmentApi.complete(sessionId, { employeeIds });
      setResult(response.data);
      return response.data;
    } catch (e) {
      setError(messageOf(e, '수료 처리하지 못했습니다.'));
      return undefined;
    } finally {
      running.current = false;
      setBusy(false);
    }
  };

  return { complete, result, error, busy };
}
