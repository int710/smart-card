import assert from "node:assert/strict";
import { existsSync, readdirSync, readFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const failures = [];
let count = 0;
const check = (condition, message) => { if (!condition) failures.push(message); };

function files(directory, extensions) {
  return readdirSync(directory, { withFileTypes: true }).flatMap(entry => {
    const name = path.join(directory, entry.name);
    return entry.isDirectory() ? files(name, extensions) : extensions.includes(path.extname(name)) ? [name] : [];
  });
}

for (const [relative, extensions, kind] of [
  ["frontend/src", [".js", ".jsx", ".css"], "web"],
  ["backend/src/main/java", [".java"], "java"],
  ["app/app/src/main/java", [".kt"], "kotlin"],
  ["jcide-applet/src/main/java", [".java"], "java"],
]) {
  const base = path.join(root, relative);
  for (const filename of files(base, extensions)) {
    count++;
    const name = path.relative(root, filename).replaceAll("\\", "/");
    const source = readFileSync(filename, "utf8");
    check(!/(?:BTTHLMS|(?:\.\.\/)+tmp)[/\\]/i.test(source), `${name}: phụ thuộc tài liệu bên ngoài project`);
    if (kind === "web") {
      for (const match of source.matchAll(/(?:\bfrom\s*|\bimport\s*\(?\s*)["'](\.[^"']+)["']/g)) {
        const target = path.resolve(path.dirname(filename), match[1]);
        check(["", ".js", ".jsx", ".css", "/index.js", "/index.jsx"].some(ext => existsSync(target + ext)), `${name}: import không tồn tại: ${match[1]}`);
        if (name.startsWith("frontend/src/core/")) {
          check(!path.relative(base, target).replaceAll("\\", "/").startsWith("features/"), `${name}: core không được phụ thuộc feature`);
        }
      }
    } else {
      const actual = source.match(/^package\s+([\w.]+)/m)?.[1];
      const expected = path.relative(base, path.dirname(filename)).split(path.sep).join(".");
      check(actual === expected, `${name}: package phải là ${expected}`);
      const imports = [...source.matchAll(/^import\s+([\w.*]+)/gm)].map(m => m[1]);
      if (kind === "kotlin" && expected.startsWith("com.example.kiosksmc.core")) {
        check(!imports.some(x => /^com\.example\.kiosksmc\.(features|app)\./.test(x)), `${name}: core không được phụ thuộc feature/app`);
      }
      if (expected.includes(".domain")) {
        check(!imports.some(x => /^(org\.springframework|jakarta\.persistence|android\.|androidx\.|org\.json)/.test(x)), `${name}: domain phải độc lập framework`);
        check(!imports.some(x => /\.(application|persistence|api|infrastructure|ui)\./.test(x)), `${name}: domain không được phụ thuộc lớp ngoài`);
      }
      if (expected.includes(".application")) {
        check(!imports.some(x => /^locker\.features\..+\.api\./.test(x)), `${name}: application không được phụ thuộc controller`);
      }
    }
  }
}

for (const old of ["frontend/src/components", "frontend/src/lib", "frontend/src/hooks", "backend/src/main/java/locker/service", "backend/src/main/resources/static"]) {
  check(!existsSync(path.join(root, old)) || files(path.join(root, old), [".java", ".js", ".jsx", ".html"]).length === 0, `Còn source/build ở đường dẫn cũ: ${old}`);
}
assert.equal(failures.length, 0, failures.join("\n"));
console.log(`Architecture OK: ${count} source files checked.`);
