#!/usr/bin/env node
/**
 * Arranca el backend (perfil `h2`, datos deterministas del seed) desde el
 * workspace de Playwright. Existencia única y cross-platform:
 *
 *  - Windows: `cmd /c backend\mvnw.cmd spring-boot:run ...`
 *  - Linux/macOS: `./backend/mvnw spring-boot:run ...`
 */
const { spawn, execSync } = require('node:child_process');
const path = require('node:path');
const fs = require('node:fs');

const backendDir = path.resolve(__dirname, '..', '..', 'backend');
const isWindows = process.platform === 'win32';
const mvnwPath = path.join(backendDir, isWindows ? 'mvnw.cmd' : 'mvnw');

// Asegurar permisos de ejecución en el wrapper de Maven (Linux/macOS)
if (!isWindows) {
  try {
    fs.accessSync(mvnwPath, fs.constants.X_OK);
  } catch {
    execSync(`chmod +x "${mvnwPath}"`, { stdio: 'inherit' });
  }
}

const backendPort = process.env.E2E_BACKEND_PORT ?? '8081';

const corsOrigins = [
  'http://localhost:4173',
  'http://127.0.0.1:4173',
  'http://localhost:5173',
  'http://127.0.0.1:5173',
].join(',');

const springApplicationJson = JSON.stringify({
  server: { port: Number(backendPort) },
  app: { cors: { 'allowed-origins': corsOrigins } },
});

const mavenArgs = isWindows
  ? [
      '/c',
      path.join(backendDir, 'mvnw.cmd'),
      '-B',
      '-ntp',
      'spring-boot:run',
      '-Dspring-boot.run.profiles=h2',
    ]
  : [
      path.join(backendDir, 'mvnw'),
      '-B',
      '-ntp',
      'spring-boot:run',
      '-Dspring-boot.run.profiles=h2',
    ];

const child = spawn(isWindows ? 'cmd.exe' : path.join(backendDir, 'mvnw'), mavenArgs, {
  cwd: backendDir,
  stdio: 'inherit',
  env: {
    ...process.env,
    SPRING_PROFILES_ACTIVE: 'h2',
    SPRING_APPLICATION_JSON: springApplicationJson,
  },
});

function shutdown(signal) {
  child.kill(signal);
}

process.on('SIGINT', () => shutdown('SIGINT'));
process.on('SIGTERM', () => shutdown('SIGTERM'));

child.on('exit', (code, signal) => {
  if (signal) {
    process.kill(process.pid, signal);
    return;
  }
  process.exit(code ?? 1);
});