// DB 없이 도구 동작을 확인한다: 가짜 db.query로 MCP 서버를 메모리 연결해 tools/list·tools/call을 부른다
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { Client } from '@modelcontextprotocol/sdk/client/index.js';
import { InMemoryTransport } from '@modelcontextprotocol/sdk/inMemory.js';
import { createServer } from './server.mjs';

function fakeDb(handler) {
  const calls = [];
  return {
    calls,
    query: async (sql, params) => {
      calls.push({ sql, params });
      return handler(sql, params);
    },
  };
}

async function connect(db) {
  const server = createServer(db);
  const client = new Client({ name: 'test', version: '0' });
  const [a, b] = InMemoryTransport.createLinkedPair();
  await Promise.all([server.connect(a), client.connect(b)]);
  return client;
}

const sessionRow = {
  id: '1', title: 'Spring Boot 입문', start_date: '2026-12-01', place: '본사', capacity: 3, status: 'OPEN',
  confirmed: '1', completed: '1', waiting: '2',
};

test('도구 두 개가 읽기 전용 표시와 함께 나온다', async () => {
  const client = await connect(fakeDb(() => ({ rows: [] })));
  const { tools } = await client.listTools();
  assert.deepEqual(tools.map((t) => t.name).sort(), ['find_enrollments_by_employee', 'get_session_status']);
  assert.ok(tools.every((t) => t.annotations?.readOnlyHint === true));
});

test('회차 현황: 수료도 정원을 차지하고(D-09) 값은 바인딩으로 넘긴다', async () => {
  const db = fakeDb(() => ({ rows: [sessionRow] }));
  const client = await connect(db);
  const res = await client.callTool({ name: 'get_session_status', arguments: { sessionId: 1 } });
  const body = JSON.parse(res.content[0].text);
  assert.equal(body.remaining, 1); // 3 - 확정 1 - 수료 1
  assert.equal(body.waiting, 2);
  assert.deepEqual(db.calls[0].params, [1]);
  assert.ok(!db.calls[0].sql.includes('1 ')); // SQL에 값을 이어 붙이지 않는다
});

test('없는 회차는 isError', async () => {
  const client = await connect(fakeDb(() => ({ rows: [] })));
  const res = await client.callTool({ name: 'get_session_status', arguments: { sessionId: 99 } });
  assert.equal(res.isError, true);
  assert.match(res.content[0].text, /회차 99/);
});

test('잘못된 입력(음수 회차, 잘못된 사번, 20건 초과)은 검증에서 막는다', async () => {
  const db = fakeDb(() => ({ rows: [] }));
  const client = await connect(db);
  for (const [name, args] of [
    ['get_session_status', { sessionId: -1 }],
    ['find_enrollments_by_employee', { employeeNo: "E1001' OR 1=1 --" }],
    ['find_enrollments_by_employee', { employeeNo: 'E1001', limit: 100 }],
  ]) {
    const res = await client.callTool({ name, arguments: args }).catch((e) => ({ isError: true, content: [{ text: e.message }] }));
    assert.equal(res.isError, true, `${name} ${JSON.stringify(args)}`);
  }
  assert.equal(db.calls.length, 0); // DB까지 가지 않는다
});

test('사원별 신청 내역: 기본 10건, 사번을 바인딩', async () => {
  const db = fakeDb(() => ({ rows: [{ id: '5', status: 'WAITING', session_id: '2', title: 'JPA 실전', start_date: '2027-01-05' }] }));
  const client = await connect(db);
  const res = await client.callTool({ name: 'find_enrollments_by_employee', arguments: { employeeNo: 'E1001' } });
  const body = JSON.parse(res.content[0].text);
  assert.equal(body.count, 1);
  assert.equal(body.enrollments[0].status, 'WAITING');
  assert.deepEqual(db.calls[0].params, ['E1001', 10]);
});

test('DB 오류는 내부 메시지를 숨기고 isError', async () => {
  const client = await connect(fakeDb(() => { throw new Error('password authentication failed for user x'); }));
  const res = await client.callTool({ name: 'get_session_status', arguments: { sessionId: 1 } });
  assert.equal(res.isError, true);
  assert.doesNotMatch(res.content[0].text, /password/);
});
