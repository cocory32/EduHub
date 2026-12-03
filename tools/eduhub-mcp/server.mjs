#!/usr/bin/env node
// EduHub 개발 DB 읽기 전용 조회 MCP 서버 (교육 5회차 7-4, PostgreSQL 버전)
// - 업무 단위 도구만 둔다. SQL은 코드에 고정하고 값만 바인딩한다 (임의 SQL 실행 도구 없음)
// - 읽기 전용은 DB 계정(eduhub_readonly)으로 강제한다. readOnlyHint는 표시일 뿐이다
// - 결과는 작게 돌려준다. 업무 오류(없는 회차 등)는 isError 결과로 돌려준다
// - stdio 서버이므로 stdout에는 MCP 메시지만 나간다. 로그는 반드시 stderr로
import { McpServer } from '@modelcontextprotocol/sdk/server/mcp.js';
import { StdioServerTransport } from '@modelcontextprotocol/sdk/server/stdio.js';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import pg from 'pg';
import { z } from 'zod';

const log = (...args) => console.error('[eduhub-mcp]', ...args);

const text = (obj) => ({ content: [{ type: 'text', text: JSON.stringify(obj) }] });
const fail = (message) => ({ isError: true, content: [{ type: 'text', text: message }] });

/** 회차 현황. 수료(COMPLETED)도 정원을 차지한다 (D-09). */
export async function getSessionStatus(db, sessionId) {
  const { rows } = await db.query(
    `SELECT s.id, c.title, s.start_date::text AS start_date, s.place, s.capacity, s.status,
            COUNT(*) FILTER (WHERE e.status = 'CONFIRMED') AS confirmed,
            COUNT(*) FILTER (WHERE e.status = 'COMPLETED') AS completed,
            COUNT(*) FILTER (WHERE e.status = 'WAITING')   AS waiting
       FROM course_session s
       JOIN course c ON c.id = s.course_id
       LEFT JOIN enrollment e ON e.session_id = s.id
      WHERE s.id = $1
      GROUP BY s.id, c.title`,
    [sessionId],
  );
  if (rows.length === 0) return null;
  const r = rows[0];
  const confirmed = Number(r.confirmed);
  const completed = Number(r.completed);
  return {
    sessionId: Number(r.id),
    title: r.title,
    startDate: r.start_date,
    place: r.place,
    status: r.status,
    capacity: r.capacity,
    confirmed,
    completed,
    waiting: Number(r.waiting),
    remaining: Math.max(0, r.capacity - confirmed - completed),
  };
}

/** 사원의 신청 내역 (최근순, 최대 limit건). 사번으로 찾는다. */
export async function findEnrollmentsByEmployee(db, employeeNo, limit) {
  const { rows } = await db.query(
    `SELECT e.id, e.status, s.id AS session_id, c.title, s.start_date::text AS start_date
       FROM employee emp
       JOIN enrollment e ON e.employee_id = emp.id
       JOIN course_session s ON s.id = e.session_id
       JOIN course c ON c.id = s.course_id
      WHERE emp.employee_no = $1
      ORDER BY e.id DESC
      LIMIT $2`,
    [employeeNo, limit],
  );
  return rows.map((r) => ({
    enrollmentId: Number(r.id),
    status: r.status,
    sessionId: Number(r.session_id),
    title: r.title,
    startDate: r.start_date,
  }));
}

export function createServer(db) {
  const server = new McpServer({ name: 'eduhub-tools', version: '1.0.0' });

  server.registerTool(
    'get_session_status',
    {
      title: '회차 현황 조회',
      description:
        '교육 회차 하나의 정원, 확정·수료·대기 인원(취소 제외), 남은 자리를 조회한다. 회차 ID를 알 때 사용. 읽기 전용.',
      inputSchema: {
        sessionId: z.number().int().positive().max(Number.MAX_SAFE_INTEGER).describe('회차 ID (course_session.id)'),
      },
      annotations: { readOnlyHint: true },
    },
    async ({ sessionId }) => {
      try {
        const status = await getSessionStatus(db, sessionId);
        return status ? text(status) : fail(`회차 ${sessionId}이(가) 없습니다.`);
      } catch (e) {
        log('get_session_status 실패:', e.message);
        return fail('회차 현황을 조회하지 못했습니다. 서버 로그(stderr)를 확인하세요.');
      }
    },
  );

  server.registerTool(
    'find_enrollments_by_employee',
    {
      title: '사원별 신청 내역 조회',
      description:
        '사번(예: E1001)으로 그 사원의 수강 신청 내역(취소 포함)을 최근순으로 조회한다. 신청 상태와 회차를 확인할 때 사용. 읽기 전용, 최대 20건.',
      inputSchema: {
        employeeNo: z.string().regex(/^[A-Z][0-9]{4}$/).describe('사번 (예: E1001, A0001)'),
        limit: z.number().int().min(1).max(20).default(10).describe('최대 건수 (1~20, 기본 10)'),
      },
      annotations: { readOnlyHint: true },
    },
    async ({ employeeNo, limit }) => {
      try {
        const rows = await findEnrollmentsByEmployee(db, employeeNo, limit);
        return text({ employeeNo, count: rows.length, enrollments: rows });
      } catch (e) {
        log('find_enrollments_by_employee 실패:', e.message);
        return fail('신청 내역을 조회하지 못했습니다. 서버 로그(stderr)를 확인하세요.');
      }
    },
  );

  return server;
}

// node server.mjs로 실행할 때만 서버를 띄운다 (테스트에서 import할 때는 띄우지 않는다)
if (process.argv[1] && fileURLToPath(import.meta.url) === resolve(process.argv[1])) {
  const url = process.env.EDUHUB_DB_READONLY_URL;
  if (!url) {
    log('환경 변수 EDUHUB_DB_READONLY_URL이 없습니다 (읽기 전용 계정 접속 URL). 값은 .env나 사용자 환경 변수에 두세요.');
    process.exit(1);
  }
  // 계정이 읽기 전용이어도, 세션도 읽기 전용 트랜잭션으로 연다 (이중 안전장치)
  const pool = new pg.Pool({
    connectionString: url,
    max: 2,
    idleTimeoutMillis: 10_000,
    statement_timeout: 5_000,
    options: '-c default_transaction_read_only=on',
  });
  // 유휴 연결이 끊겨도 서버가 죽지 않게 (다음 요청에서 새 연결을 연다)
  pool.on('error', (e) => log('DB 연결 오류:', e.message));
  const server = createServer(pool);
  await server.connect(new StdioServerTransport());
  log('준비됨 (stdio)');
  const shutdown = async () => {
    await pool.end().catch(() => {});
    process.exit(0);
  };
  process.stdin.on('end', shutdown);
  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);
}
