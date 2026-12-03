import { useCallback, useEffect, useState } from 'react';
import type { RosterResponse } from '@eduhub/api-client';
import { adminEnrollmentApi } from '@eduhub/api-client';

/** 회차 명단(FR-08)을 불러오는 훅. reload로 다시 불러온다. */
export function useRoster(sessionId: number) {
  const [data, setData] = useState<RosterResponse>();
  const [error, setError] = useState<unknown>();
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let ignore = false;
    setError(undefined);
    adminEnrollmentApi
      .roster(sessionId)
      .then((response) => {
        if (!ignore) setData(response.data);
      })
      .catch((e: unknown) => {
        if (!ignore) setError(e);
      });
    return () => {
      ignore = true;
    };
  }, [sessionId, version]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  return { data, error, reload };
}
