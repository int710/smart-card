import { cp, mkdir, rm } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import path from "node:path";

const frontendDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const distDir = path.join(frontendDir, "dist");
const staticDir = path.resolve(frontendDir, "..", "backend", "src", "main", "resources", "static");

await rm(staticDir, { recursive: true, force: true });
await mkdir(staticDir, { recursive: true });
await cp(distDir, staticDir, { recursive: true });

console.log(`Installed React build into ${staticDir}`);
