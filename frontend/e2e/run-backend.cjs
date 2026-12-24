#!/usr/bin/env node
/**
 * Arranca el backend (perfil `h2`, datos deterministas del seed) desde el
 * workspace de Playwright. Existencia única y cross-platform:
 *
 *  1. Si existe backend/target/*.jar (CI: compilado en el workflow), se
 *     ejecuta con `java -jar` — arranque en segundos.
 *  2. Si no, fallback a Maven wrapper (`mvnw spring-boot:run`) para
 *     desarrollo local (descarga dependencias la primera vez).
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

const env = {
  ...process.env,
  SPRING_PROFILES_ACTIVE: 'h2',
  SPRING_APPLICATION_JSON: springApplicationJson,
};

// 1) Preferir el JAR pre-compilado si existe (CI compila en el workflow).
const targetDir = path.join(backendDir, 'target');
const jarName = process.env.E2E_BACKEND_JAR; // permite override explícito
let jarPath = null;
if (jarName) {
  const candidate = path.join(targetDir, jarName);
  if (fs.existsSync(candidate)) jarPath = candidate;
} else if (fs.existsSync(targetDir)) {
  const jar = fs
    .readdirSync(targetDir)
    .find((f) => f.endsWith('.jar') && !f.endsWith('-sources.jar') && !f.endsWith('.original'));
  if (jar) jarPath = path.join(targetDir, jar);
}

const child = jarPath
  ? spawn('java', ['-jar', jarPath], { cwd: backendDir, stdio: 'inherit', env })
  : spawn(
      isWindows ? 'cmd.exe' : path.join(backendDir, 'mvnw'),
      isWindows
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
          ],
      { cwd: backendDir, stdio: 'inherit', env },
    );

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