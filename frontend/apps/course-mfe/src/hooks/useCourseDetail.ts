import { useCallback, useEffect, useState } from 'react';
import type { CourseDetailResponse } from '@eduhub/api-client';
import { courseApi } from '../api/courseApi';

/** 과정 상세(FR-02)를 불러오는 훅. id가 없으면(등록 화면) 호출하지 않는다. reload로 다시 불러온다. */
export function useCourseDetail(id: number | undefined) {
  const [data, setData] = useState<CourseDetailResponse>();
  const [loading, setLoading] = useState(id !== undefined);
  const [error, setError] = useState<unknown>();
  const [version, setVersion] = useState(0);

  useEffect(() => {
    if (id === undefined) {
      setLoading(false);
      return;
    }
    let ignore = false;
    setLoading(true);
    setError(undefined);
    courseApi
      .getCourse(id)
      .then((response) => {
        if (!ignore) setData(response.data);
      })
      .catch((e: unknown) => {
        if (!ignore) setError(e);
      })
      .finally(() => {
        if (!ignore) setLoading(false);
      });
    return () => {
      ignore = true;
    };
  }, [id, version]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  return { data, loading, error, reload };
}
