(function (root) {
  'use strict';
  const shuffle = (values, random = Math.random) => {
    const result = values.slice();
    for (let i = result.length - 1; i > 0; i--) {
      const j = Math.floor(random() * (i + 1));
      [result[i], result[j]] = [result[j], result[i]];
    }
    return result;
  };
  // Rải đều các bài trước khi lấy câu tiếp theo của một bài.
  function mixed(questions, count, random = Math.random) {
    const buckets = new Map();
    for (const q of questions) {
      if (!buckets.has(q.chapter)) buckets.set(q.chapter, []);
      buckets.get(q.chapter).push(q);
    }
    const groups = shuffle([...buckets.values()], random).map(g => shuffle(g, random));
    const result = [];
    while (result.length < Math.min(count, questions.length)) {
      for (const group of groups) {
        if (group.length && result.length < count) result.push(group.pop());
      }
    }
    return result;
  }
  function createSession(questions, mode, title, random = Math.random) {
    return {
      mode, title, index: 0, startedAt: Date.now(), finishedAt: null,
      items: questions.map(q => ({ id: q.id, order: shuffle([0, 1, 2, 3], random) })),
      answers: {}
    };
  }
  function score(session, questionMap) {
    const totals = { correct: 0, wrong: 0, unanswered: 0, total: session.items.length, chapters: {} };
    for (const item of session.items) {
      const q = questionMap[item.id], a = session.answers[item.id];
      const kind = !a || !a.checked || !Number.isInteger(a.choice) ? 'unanswered' :
        a.choice === q.correct ? 'correct' : 'wrong';
      totals[kind]++;
      const group = totals.chapters[q.chapter] ||= { correct: 0, wrong: 0, unanswered: 0, total: 0 };
      group[kind]++; group.total++;
    }
    totals.percent = totals.total ? Math.round(100 * totals.correct / totals.total) : 0;
    return totals;
  }
  function record(progress, question, answer) {
    if (!answer || !answer.checked || answer.recorded || !Number.isInteger(answer.choice)) return;
    const old = progress[question.id] || { attempts: 0, correct: 0 };
    const right = answer.choice === question.correct;
    progress[question.id] = { attempts: old.attempts + 1, correct: old.correct + Number(right),
      lastCorrect: right, lastAt: Date.now() };
    answer.recorded = true;
  }
  function validSession(session, questionMap) {
    return !!session && ['practice', 'exam'].includes(session.mode) &&
      typeof session.title === 'string' && Array.isArray(session.items) && session.items.length > 0 &&
      Number.isInteger(session.index) && session.index >= 0 && session.index < session.items.length &&
      session.answers && typeof session.answers === 'object' &&
      new Set(session.items.map(i => i.id)).size === session.items.length &&
      session.items.every(i => questionMap[i.id] && Array.isArray(i.order) &&
        i.order.length === 4 && [...i.order].sort().join() === '0,1,2,3') &&
      Object.entries(session.answers).every(([id, a]) => questionMap[id] && a &&
        Number.isInteger(a.choice) && a.choice >= 0 && a.choice < 4);
  }
  const api = { shuffle, mixed, createSession, score, record, validSession };
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  root.QuizCore = api;
})(typeof window !== 'undefined' ? window : globalThis);
