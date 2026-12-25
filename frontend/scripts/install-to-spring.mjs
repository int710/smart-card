import { access } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import path from "node:path";

const frontendDir = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  "..",
);
const distDir = path.join(frontendDir, "dist");
await access(path.join(distDir, "index.html"));
console.log(
  `React build ready in ${distDir}. Maven packages this directory into the backend JAR.`,
);
