package com.example.eduhub.enrollment.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

  boolean existsBySessionIdAndEmployeeIdAndStatusIn(
      Long sessionId, Long employeeId, Collection<EnrollmentStatus> statuses);

  long countBySessionIdAndStatus(Long sessionId, EnrollmentStatus status);

  long countBySessionIdAndStatusIn(Long sessionId, Collection<EnrollmentStatus> statuses);

  /** 같은 회차에서 이 신청보다 먼저(id가 작은) 대기 중인 신청 수. 대기 순번 = 이 값 + 1 (FR-05). */
  @Query(
      """
      select count(e) from Enrollment e
      where e.session.id = :sessionId and e.status = :status and e.id < :id
      """)
  long countAhead(
      @Param("sessionId") Long sessionId,
      @Param("status") EnrollmentStatus status,
      @Param("id") Long id);

  /** 대기 1순위. 승급 대상이다 (FR-06). */
  Optional<Enrollment> findFirstBySessionIdAndStatusOrderByIdAsc(
      Long sessionId, EnrollmentStatus status);

  /**
   * FR-07: 과정·회차·대기 순번까지 쿼리 한 번으로 읽는다 (N+1 없음). 대기 순번은 countAhead와 같은 규칙(같은 회차 WAITING 중 id 순)의
   * rank다. status가 null이면 전체.
   */
  @Query(
      """
      select new com.example.eduhub.enrollment.domain.MyEnrollmentRow(
          e.id, s.id, c.title, s.startDate, s.place, e.status,
          (select count(w) from Enrollment w
            where w.session = s
              and w.status = com.example.eduhub.enrollment.domain.EnrollmentStatus.WAITING
              and w.id <= e.id),
          e.createdAt)
      from Enrollment e join e.session s join s.course c
      where e.employeeId = :employeeId and (:status is null or e.status = :status)
      order by e.createdAt desc, e.id desc
      """)
  List<MyEnrollmentRow> findMyEnrollments(
      @Param("employeeId") Long employeeId, @Param("status") EnrollmentStatus status);

  /**
   * FR-08: 회차 명단을 사원 정보와 함께 쿼리 한 번으로 읽는다. id 순(= 대기 순번 순). enrollment.employee_id에는 FK가 없으므로 left
   * join으로 읽는다: employee 행이 없어도 신청은 명단에 남고(사번·이름 null), 대기 순번이 FR-05·승급과 어긋나지 않는다.
   */
  @Query(
      """
      select new com.example.eduhub.enrollment.domain.RosterRow(
          e.id, e.employeeId, m.employeeNo, m.name, e.status)
      from Enrollment e left join Employee m on m.id = e.employeeId
      where e.session.id = :sessionId and e.status in :statuses
      order by e.id
      """)
  List<RosterRow> findRoster(
      @Param("sessionId") Long sessionId, @Param("statuses") Collection<EnrollmentStatus> statuses);

  /** FR-08: 수료 처리 대상 신청. 같은 사원의 취소 이력이 여러 건일 수 있어 id 순으로 모두 읽는다. */
  List<Enrollment> findBySessionIdAndEmployeeIdIn(Long sessionId, Collection<Long> employeeIds);

  /** 엔티티를 영속성 컨텍스트에 올리지 않고 회차 id만 읽는다. 회차 락을 잡은 뒤 신청을 새로 읽기 위해 쓴다. */
  @Query("select e.session.id from Enrollment e where e.id = :id")
  Optional<Long> findSessionIdById(@Param("id") Long id);
}
