// Shared layout discovery for the Node-based checks.
// Works with the working repo (front-end) and the export (frontend).
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

export const repoRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
export const backendDir = fs.existsSync(path.join(repoRoot, 'backend', 'pom.xml'))
  ? path.join(repoRoot, 'backend')
  : repoRoot
export const frontendDir = fs.existsSync(path.join(repoRoot, 'frontend', 'package.json'))
  ? path.join(repoRoot, 'frontend')
  : path.join(repoRoot, 'front-end')
export const docsDir = path.join(repoRoot, 'docs')