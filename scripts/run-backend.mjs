#!/usr/bin/env node
/**
 * Launcher multiplataforma del backend.
 *
 *   node scripts/run-backend.mjs                                 # perfil por defecto (postgres)
 *   node scripts/run-backend.mjs -Dspring-boot.run.profiles=h2   # perfil h2
 *
 * Requisitos: JDK 17 en el PATH (o JAVA_HOME apuntando a el). El wrapper de
 * Maven no lo instala: solo lo localiza.
 */
import { spawn } from 'node:child_process';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const backendDir = resolve(here, '..', 'backend');
const isWindows = process.platform === 'win32';

const args = ['-B', '-ntp', 'spring-boot:run', ...process.argv.slice(2)];

const child = isWindows
  ? spawn(resolve(backendDir, 'mvnw.cmd'), args, {
      cwd: backendDir,
      stdio: 'inherit',
      shell: true, // mvnw.cmd necesita cmd.exe para resolver el wrapper
    })
  : spawn(resolve(backendDir, 'mvnw'), args, {
      cwd: backendDir,
      stdio: 'inherit',
    });

child.on('error', (err) => {
  console.error(
    `[run-backend] No se pudo arrancar el backend: ${err.message}\n` +
      '  Verifique que el JDK 17 esta en el PATH y que backend/mvnw es ejecutable\n' +
      '  (en Linux/macOS: chmod +x backend/mvnw).',
  );
  process.exit(1);
});

child.on('exit', (code, signal) => {
  if (signal) {
    process.kill(process.pid, signal);
    return;
  }
  process.exit(code ?? 1);
});