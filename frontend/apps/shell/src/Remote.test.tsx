import { lazy } from 'react';
import { render, screen } from '@testing-library/react';
import { Remote } from './Remote';

// remote 서버가 꺼진 상황: lazy import가 실패한다
const Broken = lazy(() => Promise.reject(new Error('remoteEntry.js 로딩 실패')));
const Working = lazy(() => Promise.resolve({ default: () => <p>과정 상세</p> }));

beforeEach(() => jest.spyOn(console, 'error').mockImplementation(() => undefined));
afterEach(() => jest.restoreAllMocks());

test('remote를 못 불러오면 그 자리에만 안내가 나온다', async () => {
  render(
    <Remote>
      <Broken />
    </Remote>,
  );
  expect(await screen.findByText(/이 화면을 불러오지 못했습니다/)).toBeInTheDocument();
});

test('안쪽 remote가 실패해도 바깥 remote 화면은 그대로 보인다 (슬롯 조립)', async () => {
  render(
    <Remote>
      <Working />
      <Remote>
        <Broken />
      </Remote>
    </Remote>,
  );
  expect(await screen.findByText('과정 상세')).toBeInTheDocument();
  expect(await screen.findByText(/이 화면을 불러오지 못했습니다/)).toBeInTheDocument();
});
