-- FR-09: 신청 확정·대기 승급 알림 기록. 발송(메일·메신저)은 나중에 이 기록을 읽어 처리한다.
CREATE TABLE notification (
    id            BIGSERIAL    PRIMARY KEY,
    employee_id   BIGINT       NOT NULL REFERENCES employee (id),
    enrollment_id BIGINT       NOT NULL REFERENCES enrollment (id),
    type          VARCHAR(30)  NOT NULL CHECK (type IN ('ENROLLMENT_CONFIRMED', 'WAITLIST_PROMOTED')),
    message       VARCHAR(200) NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL
);
-- 같은 신청에 같은 종류의 알림은 한 번만 (CLAUDE.md 6: 중복 방지는 DB 유니크 제약)
CREATE UNIQUE INDEX ux_notification_enrollment_type ON notification (enrollment_id, type);
CREATE INDEX ix_notification_employee ON notification (employee_id, created_at DESC);
