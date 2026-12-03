// 최상위 import를 두면 모듈이 되어 ambient 선언이 깨지므로 import() 타입을 쓴다.
declare module 'courseMfe/CourseListPage' {
  export const CourseListPage: import('react').ComponentType;
}
declare module 'courseMfe/CourseDetailPage' {
  const CourseDetailPage: import('react').ComponentType<{
    renderSessionAction?: (
      session: import('@eduhub/api-client').SessionResponse,
      reload: () => void,
    ) => import('react').ReactNode;
  }>;
  export default CourseDetailPage;
}
declare module 'courseMfe/CourseFormPage' {
  const CourseFormPage: import('react').ComponentType;
  export default CourseFormPage;
}
declare module 'courseMfe/AdminCoursesPage' {
  const AdminCoursesPage: import('react').ComponentType;
  export default AdminCoursesPage;
}
declare module 'enrollmentMfe/EnrollButton' {
  const EnrollButton: import('react').ComponentType<{
    sessionId: number;
    onEnrolled?: () => void;
  }>;
  export default EnrollButton;
}
declare module 'enrollmentMfe/MyEnrollmentsPage' {
  const MyEnrollmentsPage: import('react').ComponentType;
  export default MyEnrollmentsPage;
}
declare module 'enrollmentMfe/RosterPage' {
  const RosterPage: import('react').ComponentType;
  export default RosterPage;
}
