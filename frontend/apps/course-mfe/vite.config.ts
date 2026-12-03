import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { federation } from '@module-federation/vite';

// CORS 대신 개발 서버 프록시를 쓴다: 브라우저는 같은 출처(3001)의 /api만 부르고, Vite가 8080으로 넘긴다.
// 그래서 백엔드에 CORS 설정이 필요 없고, 생성 클라이언트의 basePath는 '' 이다.
// 빌드 결과를 확인하는 preview도 같은 프록시가 필요하다.
const proxy = { '/api': 'http://localhost:8080' };

export default defineConfig(({ mode }) => ({
  plugins: [
    react(),
    federation({
      name: 'courseMfe',
      filename: 'remoteEntry.js',
      exposes: {
        './CourseListPage': './src/pages/CourseListPage.tsx',
        './CourseDetailPage': './src/pages/CourseDetailPage.tsx',
        './CourseFormPage': './src/pages/CourseFormPage.tsx',
        './AdminCoursesPage': './src/pages/AdminCoursesPage.tsx',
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
  base: mode === 'deploy' ? '/mfe/course/' : '/',
  build: { target: 'esnext' },
  server: { port: 3001, strictPort: true, proxy },
  preview: { port: 3001, strictPort: true, proxy },
}));
