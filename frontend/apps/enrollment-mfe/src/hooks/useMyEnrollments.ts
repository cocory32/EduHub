import { useCallback, useEffect, useState } from 'react';
import type { GetMyEnrollmentsStatusEnum, MyEnrollmentResponse } from '@eduhub/api-client';
import { enrollmentApi } from '@eduhub/api-client';

/** 내 신청 내역(FR-07)을 상태별로 불러오는 훅. reload로 다시 불러온다 (취소 후 대기자 자동 확정 반영). */
export function useMyEnrollments(status?: GetMyEnrollmentsStatusEnum) {
  const [data, setData] = useState<MyEnrollmentResponse[]>();
  const [error, setError] = useState<unknown>();
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let ignore = false;
    setError(undefined);
    enrollmentApi
      .getMyEnrollments(status)
      .then((response) => {
        if (!ignore) setData(response.data);
      })
      .catch((e: unknown) => {
        if (!ignore) setError(e);
      });
    return () => {
      ignore = true;
    };
  }, [status, version]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  return { data, error, reload };
}
