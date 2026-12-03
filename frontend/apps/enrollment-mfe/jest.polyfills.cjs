// react-router 7이 jsdom 환경에서 TextEncoder를 요구한다 (jsdom에는 없음)
const { TextDecoder, TextEncoder } = require('util');

Object.assign(globalThis, { TextEncoder, TextDecoder });
