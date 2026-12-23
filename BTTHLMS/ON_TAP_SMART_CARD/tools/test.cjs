// node tools/test.cjs — không cần thư viện ngoài cho kiểm tra ngân hàng và engine.
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const assert = require('node:assert/strict');
const { createHash } = require('node:crypto');
const root = path.resolve(__dirname, '..');
const context = { window: {} };
vm.runInNewContext(fs.readFileSync(path.join(root, 'bank.js'), 'utf8'), context);
const bank = context.window.SMARTCARD_BANK;
const core = require('../core.js');
const map = Object.fromEntries(bank.questions.map(q => [q.id, q]));
let tests = 0;
function test(name, fn) { fn(); tests++; console.log('PASS ' + name); }
test('120 câu duy nhất, 12 bài, mỗi câu 4 lựa chọn có lý do', () => {
  assert.equal(bank.questions.length, 120);
  assert.equal(Object.keys(map).length, 120);
  assert.equal(bank.chapters.length, 12);
  for (const q of bank.questions) {
    assert.equal(q.options.length, 4);
    assert.equal(new Set(q.options.map(a => a.text)).size, 4);
    assert.ok(q.options.every(a => a.text && a.reason));
    assert.ok(q.explanation && q.citations.length);
    assert.ok(q.correct >= 0 && q.correct < 4);
  }
});
test('Mỗi bài đủ 3 dễ, 3 vừa, 4 khó', () => {
  for (const c of bank.chapters) {
    const items = bank.questions.filter(q => q.chapter === c.id);
    assert.equal(items.length, 10);
    [3, 3, 4].forEach((n, i) => assert.equal(items.filter(q => q.level === i + 1).length, n));
  }
});
test('14 PDF, 197 trang; bản sao khớp SHA-256; đủ nguồn được sử dụng', () => {
  assert.equal(bank.documents.length, 14);
  assert.equal(bank.documents.reduce((n, d) => n + d.pages, 0), 197);
  const used = new Set();
  for (const d of bank.documents) {
    assert.equal(createHash('sha256').update(fs.readFileSync(path.join(root, 'tai-lieu', d.file))).digest('hex'), d.sha256);
  }
  for (const q of bank.questions) for (const c of q.citations) {
    const d = bank.documents.find(d => d.id === c.doc);
    assert.ok(d && c.page >= 1 && c.page <= d.pages && c.excerpt.length > 20);
    if (c.kind === 'figure') assert.ok(fs.existsSync(path.join(root, c.image)));
    else assert.ok(c.anchor);
    used.add(c.doc);
  }
  assert.equal(used.size, 14);
});
test('Trộn không mất/lặp phần tử và không sửa mảng gốc', () => {
  const a = [0, 1, 2, 3], b = core.shuffle(a, () => 0);
  assert.deepEqual(a, [0, 1, 2, 3]); assert.deepEqual([...b].sort(), a); assert.notDeepEqual(b, a);
});
test('Tổng hợp 20/40/60/120: đủ câu, không lặp, cân bằng giữa các bài', () => {
  for (const count of [20, 40, 60, 120]) for (let run = 0; run < 20; run++) {
    const exam = core.mixed(bank.questions, count);
    assert.equal(exam.length, count); assert.equal(new Set(exam.map(q => q.id)).size, count);
    const counts = bank.chapters.map(c => exam.filter(q => q.chapter === c.id).length);
    assert.ok(Math.max(...counts) - Math.min(...counts) <= 1);
  }
});
test('Chấm theo mã đáp án gốc sau trộn; câu chưa kiểm tra không được cộng điểm', () => {
  const s = core.createSession(bank.questions.slice(0, 4), 'practice', 'Test', () => 0);
  assert.ok(core.validSession(s, map));
  s.answers[s.items[0].id] = { choice: 0, checked: true };
  s.answers[s.items[1].id] = { choice: 1, checked: true };
  s.answers[s.items[2].id] = { choice: 0, checked: false };
  const r = core.score(s, map);
  assert.equal(r.correct, 1); assert.equal(r.wrong, 1); assert.equal(r.unanswered, 2); assert.equal(r.percent, 25);
  assert.notEqual(s.items[0].order.indexOf(0), 0);
});
test('Ghi tiến độ đúng một lần cho một câu đã chấm trong phiên', () => {
  const progress = {}, q = bank.questions[0], a = { choice: q.correct, checked: false };
  core.record(progress, q, a); assert.equal(Object.keys(progress).length, 0);
  a.checked = true; core.record(progress, q, a); core.record(progress, q, a);
  assert.equal(progress[q.id].attempts, 1); assert.equal(progress[q.id].correct, 1);
  core.record(progress, q, { choice: 1, checked: true });
  assert.equal(progress[q.id].attempts, 2); assert.equal(progress[q.id].lastCorrect, false);
});
test('Lưu/khôi phục phiên; từ chối trộn đáp án hỏng và câu trùng', () => {
  const s = core.createSession(bank.questions.slice(0, 4), 'exam', 'Test');
  assert.ok(core.validSession(JSON.parse(JSON.stringify(s)), map));
  s.items[0].order = [0, 0, 1, 2]; assert.equal(core.validSession(s, map), false);
  const s2 = core.createSession(bank.questions.slice(0, 4), 'exam', 'Test');
  s2.items[1] = s2.items[0]; assert.equal(core.validSession(s2, map), false);
});
console.log(`\n${tests}/${tests} nhóm kiểm tra đạt.`);
