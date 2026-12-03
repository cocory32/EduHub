import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { federation } from '@module-federation/vite';

// CORS 대신 개발 서버 프록시를 쓴다: 브라우저는 같은 출처(3000)의 /api만 부르고, Vite가 8080으로 넘긴다.
const proxy = { '/api': 'http://localhost:8080' };

export default defineConfig(({ mode }) => {
  // deploy 빌드는 한 주소(백엔드)의 /mfe/<앱>/ 아래에서 remote를 불러온다. 그 외에는 개발 서버 주소.
  const deploy = mode === 'deploy';
  const entry = (port: number, path: string) =>
    deploy ? `/mfe/${path}/remoteEntry.js` : `http://localhost:${port}/remoteEntry.js`;

  return {
    plugins: [
      react(),
      federation({
        name: 'shell',
        remotes: {
          courseMfe: {
            type: 'module',
            name: 'courseMfe',
            entry: entry(3001, 'course'),
          },
          enrollmentMfe: {
            type: 'module',
            name: 'enrollmentMfe',
            entry: entry(3002, 'enrollment'),
          },
        },
        shared: {
          react: { singleton: true, requiredVersion: '^18.0.0' },
          'react-dom': { singleton: true, requiredVersion: '^18.0.0' },
          'react-router-dom': { singleton: true },
          '@mui/material': { singleton: true },
          '@emotion/react': { singleton: true },
          '@eduhub/api-client': { singleton: true },
        },
        dts: false,
      }),
    ],
    build: { target: 'esnext' },
    server: { port: 3000, strictPort: true, proxy },
    preview: { port: 3000, strictPort: true, proxy },
  };
});
