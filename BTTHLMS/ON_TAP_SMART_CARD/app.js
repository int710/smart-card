(function () {
  'use strict';
  const bank = window.SMARTCARD_BANK, core = window.QuizCore;
  const questions = Object.fromEntries(bank.questions.map(q => [q.id, q]));
  const chapters = Object.fromEntries(bank.chapters.map(c => [c.id, c]));
  const docs = Object.fromEntries(bank.documents.map(d => [d.id, d]));
  const main = document.getElementById('content'), nav = document.getElementById('navigation');
  const storageKey = 'smartcard-study-v1';
  const levels = { 1: 'Dễ · Cốt lõi', 2: 'Vừa · Hiểu bài', 3: 'Khó · Vận dụng' };
  let storageOK = true;
  function emptyState() { return { version: bank.version, progress: {}, history: [], session: null }; }
  function load() {
    try {
      const saved = JSON.parse(localStorage.getItem(storageKey));
      if (!saved || saved.version !== bank.version) return emptyState();
      const value = emptyState();
      if (saved.progress && typeof saved.progress === 'object') {
        for (const [id, p] of Object.entries(saved.progress)) {
          if (questions[id] && p && Number.isInteger(p.attempts) && p.attempts > 0 &&
            Number.isInteger(p.correct) && p.correct >= 0 && p.correct <= p.attempts && typeof p.lastCorrect === 'boolean') value.progress[id] = p;
        }
      }
      value.history = Array.isArray(saved.history) ? saved.history.filter(h => h && Number.isFinite(h.percent) && typeof h.title === 'string' && Number.isFinite(h.at)).slice(0, 10) : [];
      if (core.validSession(saved.session, questions)) value.session = saved.session;
      return value;
    } catch (_) { storageOK = false; return emptyState(); }
  }
  let state = load();
  const esc = value => String(value).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const btn = (text, action, cls = '', attrs = '') => `<button type="button" class="btn ${cls}" data-action="${action}" ${attrs}>${text}</button>`;
  const pdfURL = (id, page = 1) => `tai-lieu/${encodeURIComponent(docs[id].file)}#page=${page}`;
  const wrongIDs = () => Object.keys(state.progress).filter(id => !state.progress[id].lastCorrect);
  const countDone = items => items.filter(q => state.progress[q.id]).length;
  function save() {
    try { localStorage.setItem(storageKey, JSON.stringify(state)); }
    catch (_) { storageOK = false; toast('Trình duyệt không cho lưu. Bạn vẫn làm bài được trong phiên này.'); }
  }
  function toast(text) {
    const node = document.getElementById('notice'); node.textContent = text; node.classList.add('visible');
    clearTimeout(toast.timer); toast.timer = setTimeout(() => node.classList.remove('visible'), 4500);
  }
  async function confirmAction(title, message, ok = 'Tiếp tục') {
    const dialog = document.getElementById('confirm-dialog');
    document.getElementById('dialog-title').textContent = title;
    document.getElementById('dialog-message').textContent = message;
    document.getElementById('dialog-ok').textContent = ok;
    return new Promise(resolve => {
      dialog.addEventListener('close', () => resolve(dialog.returnValue === 'confirm'), { once: true });
      dialog.showModal();
    });
  }
  function go(route) { if (location.hash === '#' + route) render(); else location.hash = route; }
  function heading(kicker, title, text) {
    return `<div class="page-heading"><span class="eyebrow">${kicker}</span><h1>${title}</h1>${text ? `<p>${text}</p>` : ''}</div>`;
  }
  function drawNav() {
    const route = location.hash.slice(1) || 'home';
    nav.innerHTML = `<a class="nav-link ${route === 'home' ? 'active' : ''}" href="#home"><span>⌂</span>Tổng quan</a>
      <a class="nav-link ${route === 'exam' ? 'active' : ''}" href="#exam"><span>▤</span>Bài tổng hợp</a>
      <a class="nav-link ${route === 'wrong' ? 'active' : ''}" href="#wrong"><span>↺</span>Câu cần ôn lại <em>${wrongIDs().length}</em></a>` +
      [['theory', 'LÝ THUYẾT'], ['practice', 'THỰC HÀNH'], ['supplement', 'BỔ SUNG']].map(([id, title]) =>
        `<div class="nav-section">${title}</div>` + bank.chapters.filter(c => c.group === id).map(c =>
          `<a class="lesson-link ${route === 'chapter/' + c.id ? 'active' : ''}" href="#chapter/${c.id}"><span>${c.label.slice(-2)}</span>${esc(c.title)}</a>`).join('')).join('') +
      `<a class="nav-link library-link ${route === 'library' ? 'active' : ''}" href="#library"><span>▱</span>Thư viện PDF</a>`;
  }
  function chapterCard(c) {
    const items = bank.questions.filter(q => q.chapter === c.id), done = countDone(items);
    const correct = items.filter(q => state.progress[q.id]?.lastCorrect).length;
    return `<a class="lesson-card" href="#chapter/${c.id}"><div class="card-top"><span class="eyebrow">${c.label}</span><span class="arrow">↗</span></div>
      <h3>${esc(c.title)}</h3><p>${esc(c.description)}</p><div class="card-tags"><span>10 câu</span><span>Dễ → Khó</span></div>
      <div class="mini-progress" aria-hidden="true"><i style="width:${done * 10}%"></i></div><div class="card-bottom"><span>Đã ôn ${done}/10</span><span>Đúng gần nhất ${correct}</span></div></a>`;
  }
  function home() {
    const done = Object.keys(state.progress).length, correct = Object.values(state.progress).filter(p => p.lastCorrect).length;
    const active = state.session && !state.session.finishedAt;
    return `<section class="hero"><div class="hero-copy"><span class="eyebrow">TỪ HIỂU BÀI ĐẾN LÀM CHẮC</span><h1>Thẻ nhỏ.<br>Kiến thức <span>vững.</span></h1><p>Ôn từng bài từ cốt lõi đến vận dụng.<br>Làm tổng hợp và hiểu vì sao mỗi đáp án đúng, sai.</p><div class="button-row"><a class="btn light" href="#chapter/lt1">Bắt đầu từ bài 1 <span>→</span></a><a class="hero-link" href="#exam">Làm bài tổng hợp ↗</a></div></div><div class="hero-art" aria-hidden="true"><div class="smart-card"><span>JAVA CARD / STUDY</span><div class="card-chip">▦</div><div class="card-lines"></div><strong>HỌC • HIỂU • VẬN DỤNG</strong><small>120 CÂU HỎI / CÓ NGUỒN</small></div><span class="art-label">01 / KẾT NỐI TRI THỨC</span></div></section>
      ${active ? `<section class="resume-banner"><div><strong>Bạn có bài đang làm</strong><p>${esc(state.session.title)} · Câu ${state.session.index + 1}/${state.session.items.length}</p></div><a class="btn" href="#quiz">Tiếp tục →</a></section>` : ''}
      <section class="stats" aria-label="Tiến độ học"><div><b>${done}<small>/120</small></b><span>Câu đã chấm</span></div><div><b>${correct}</b><span>Đúng ở lần gần nhất</span></div><div><b>${wrongIDs().length}</b><span>Câu cần ôn lại</span></div><div><b>14<small> PDF</small></b><span>Nguồn để đối chiếu</span></div></section>
      <div class="section-heading"><div><span class="eyebrow">LỘ TRÌNH ÔN TẬP</span><h2>Chọn bài bạn muốn nắm chắc</h2></div><p>3 câu dễ · 3 câu vừa · 4 câu khó / bài</p></div>` +
      [['theory', '01', 'Nền tảng lý thuyết'], ['practice', '02', 'Hiểu qua thực hành'], ['supplement', '03', 'Mở rộng & đọc đề']].map(([id, n, title]) =>
        `<section class="chapter-group"><h2 class="group-title"><span>${n}</span>${title}</h2><div class="lesson-grid">${bank.chapters.filter(c => c.group === id).map(chapterCard).join('')}</div></section>`).join('') +
      `<section class="method-panel"><span class="eyebrow">CÁCH DÙNG</span><h2>Chọn. Kiểm tra. Hiểu lại.</h2><div class="method-grid"><p><b>01 · Ôn từng bài</b>Chọn mức độ, trả lời rồi xem giải thích ngay. Mỗi phương án đều có lý do.</p><p><b>02 · Làm tổng hợp</b>Câu hỏi trộn đều các bài. Chỉ hiện đáp án sau khi bạn nộp.</p><p><b>03 · Đọc lại nguồn</b>Mở PDF đúng trang để đối chiếu. Câu vận dụng được ghi rõ trong câu hỏi.</p></div></section>` + historyBlock();
  }
  function historyBlock() {
    if (!state.history.length) return '';
    return `<section class="history"><h2>Lần ôn gần đây</h2>${state.history.slice(0, 5).map(h => `<div><span>${esc(h.title)}<small>${esc(new Date(h.at).toLocaleString('vi-VN'))}</small></span><b>${h.percent}%</b></div>`).join('')}</section>`;
  }
  function chapterPage(id) {
    const c = chapters[id]; if (!c) return home();
    return heading(c.label, esc(c.title), esc(c.description)) + `<div class="two-columns"><section class="panel"><h2>Kiến thức cần nắm</h2><ul class="core-list">${c.core.map(t => `<li>${esc(t)}</li>`).join('')}</ul><div class="info-note">Ôn theo thứ tự dễ → khó để kiểm tra nền tảng trước khi vận dụng.</div><h2 class="spaced">Chọn mức độ</h2><div class="level-options"><label><input type="radio" name="level" value="all" checked><span><b>Tất cả mức độ</b><small>10 câu · từ dễ đến khó</small></span></label>${[1, 2, 3].map(l => `<label><input type="radio" name="level" value="${l}"><span><b>${levels[l]}</b><small>${l === 3 ? 4 : 3} câu · ${l === 1 ? 'nhớ đúng kiến thức chính' : l === 2 ? 'hiểu ý nghĩa và phân biệt' : 'theo dõi ví dụ, áp dụng yêu cầu'}</small></span></label>`).join('')}</div>${btn('Bắt đầu ôn bài →', 'start-chapter', '', `data-id="${id}"`)}</section><aside class="panel source-summary"><span class="eyebrow">ĐỌC CÙNG BÀI HỌC</span><h2>Tài liệu của bài</h2>${c.documents.map(id => `<a target="_blank" rel="noopener" href="${pdfURL(id)}"><span>PDF</span><b>${esc(docs[id].title)}</b><small>${docs[id].pages} trang · Mở tài liệu ↗</small></a>`).join('')}<p>Số trang dẫn nguồn là thứ tự trang trong PDF, tính cả bìa. Các giải thích được viết từ tài liệu này, không thêm kiến thức ngoài giáo trình.</p></aside></div>`;
  }
  function examPage() {
    return heading('KIỂM TRA MỨC ĐỘ NẮM BÀI', 'Bài tổng hợp', 'Trộn câu từ cả 12 nhóm bài; chỉ hiện giải thích sau khi nộp.') + `<div class="two-columns"><section class="panel"><h2>Bạn muốn làm bao nhiêu câu?</h2><div class="exam-counts">${[20, 40, 60, 120].map(n => `<label><input type="radio" name="exam-count" value="${n}" ${n === 40 ? 'checked' : ''}><span><b>${n}</b> câu</span></label>`).join('')}</div><ul class="core-list"><li>Lấy câu luân phiên giữa các bài để phân bố đều.</li><li>Trộn câu và vị trí phương án; có đủ mức dễ, vừa, khó trong ngân hàng.</li><li>Không giới hạn thời gian. Có thể quay lại đổi lựa chọn trước khi nộp.</li><li>Câu chưa trả lời được tính riêng, không cộng điểm đúng.</li></ul>${btn('Tạo bài tổng hợp →', 'start-exam')}</section><aside class="exam-aside"><span class="large-mark">?</span><h2>Hiểu lý do,<br>ghi nhớ lâu hơn.</h2><p>Điểm số cho biết phần cần ôn. Giải thích và trang PDF giúp bạn lấp đúng chỗ còn thiếu.</p></aside></div>`;
  }
  function wrongPage() {
    const ids = wrongIDs();
    return heading('HỌC TỪ LẦN TRƯỚC', 'Câu cần ôn lại', 'Những câu trả lời sai ở lần chấm gần nhất. Trả lời đúng lại để đưa câu ra khỏi danh sách.') + `<section class="panel">${ids.length ? `<div class="section-heading"><h2>${ids.length} câu đang cần ôn</h2>${btn('Ôn lại tất cả →', 'start-wrong')}</div><div class="wrong-list">${ids.map(id => `<p><span class="badge level-${questions[id].level}">${levels[questions[id].level]}</span><b>${esc(questions[id].prompt)}</b><small>${esc(chapters[questions[id].chapter].label)} · ${esc(chapters[questions[id].chapter].title)}</small></p>`).join('')}</div>` : `<div class="empty"><span>✓</span><h2>Chưa có câu nào cần ôn lại</h2><p>Làm một bài để tìm phần kiến thức cần củng cố.</p><a href="#home" class="btn">Chọn bài ôn</a></div>`}</section>`;
  }
  function citations(q) {
    return `<div class="citations"><h3>Nguồn đối chiếu <span>${q.citations.length} ${q.citations.length === 1 ? 'trích dẫn' : 'trích dẫn'}</span></h3>${q.citations.map(c => `<article class="citation"><div class="citation-title"><span class="pdf-tag">PDF</span><a target="_blank" rel="noopener" href="${pdfURL(c.doc, c.page)}">${esc(docs[c.doc].title)} · trang ${c.page} ↗</a></div><small class="filename">${esc(docs[c.doc].file)}</small>${c.kind === 'figure' ? `<p class="figure-note"><b>Diễn giải sơ đồ:</b> ${esc(c.excerpt)}</p><details><summary>Xem ảnh trang PDF gốc</summary><a href="${pdfURL(c.doc, c.page)}" target="_blank" rel="noopener"><img src="${c.image}" alt="Trang ${c.page} của ${esc(docs[c.doc].title)}" loading="lazy"></a></details>` : `<span class="quote-label">TRÍCH VĂN BẢN TỪ PDF</span><blockquote>${esc(c.excerpt)}</blockquote>`}</article>`).join('')}<p class="source-footnote">Trang tính từ đầu PDF, kể cả bìa. Văn bản trích có thể bị dính chữ do lớp chữ của bản gốc; mở PDF để xem bố cục đầy đủ.</p></div>`;
  }
  function feedback(q, item, a) {
    const answered = a && a.checked, right = answered && a.choice === q.correct;
    return `<section class="explanation" aria-label="Giải thích đáp án"><div class="feedback-banner ${right ? 'right' : answered ? 'incorrect' : 'skipped'}"><b>${right ? '✓ Chính xác' : answered ? 'Đáp án chưa đúng' : 'Câu chưa trả lời'}</b><span>Đáp án đúng: ${'ABCD'[item.order.indexOf(q.correct)]}. ${esc(q.options[q.correct].text)}</span></div><h2>Hiểu đáp án</h2><p class="main-explanation">${esc(q.explanation)}</p><details open><summary>Vì sao từng phương án đúng hoặc sai?</summary><div class="reasons">${item.order.map((idx, pos) => `<div class="reason ${idx === q.correct ? 'correct-reason' : ''}"><span>${'ABCD'[pos]}</span><div><b>${esc(q.options[idx].text)}</b><p>${esc(q.options[idx].reason)}</p></div></div>`).join('')}</div></details>${citations(q)}</section>`;
  }
  function quizPage() {
    const s = state.session; if (!s) return heading('CHƯA CÓ BÀI ĐANG LÀM', 'Chọn một bài để bắt đầu', '') + `<a class="btn" href="#home">Về tổng quan</a>`;
    const item = s.items[s.index], q = questions[item.id], a = s.answers[q.id];
    const finished = !!s.finishedAt, show = finished || (s.mode === 'practice' && a?.checked);
    const locked = finished || !!a?.checked;
    const answered = s.items.filter(i => Number.isInteger(s.answers[i.id]?.choice)).length;
    const graded = s.items.filter(i => s.answers[i.id]?.checked).length;
    return `<div class="quiz-heading"><div><span class="eyebrow">${finished ? 'XEM LẠI BÀI LÀM' : s.mode === 'exam' ? 'BÀI TỔNG HỢP' : 'ÔN TỪNG BÀI'}</span><h1>${esc(s.title)}</h1></div>${finished ? `<a class="btn secondary" href="#results">Xem kết quả</a>` : btn(s.mode === 'exam' ? 'Nộp bài' : 'Kết thúc lượt ôn', 'finish', 'secondary')}</div>
      <div class="quiz-layout"><section class="question-panel"><div class="question-meta"><span>Câu <b>${s.index + 1}</b> / ${s.items.length}</span><span class="badge level-${q.level}">${levels[q.level]}</span></div><div class="quiz-progress"><i style="width:${100 * (s.index + 1) / s.items.length}%"></i></div><p class="question-chapter">${esc(chapters[q.chapter].label)} / ${esc(chapters[q.chapter].title)}</p><h2 class="question-text" id="question-title">${esc(q.prompt)}</h2><div class="answers" role="group" aria-labelledby="question-title">${item.order.map((idx, pos) => {
        const selected = a?.choice === idx;
        const color = show && idx === q.correct ? ' correct' : show && selected ? ' wrong' : '';
        return `<button type="button" class="answer${selected ? ' selected' : ''}${color}" data-action="answer" data-choice="${idx}" aria-pressed="${selected}" ${locked ? 'disabled' : ''}><span class="answer-letter">${'ABCD'[pos]}</span><span>${esc(q.options[idx].text)}</span>${show && idx === q.correct ? '<b class="answer-mark">✓ Đúng</b>' : show && selected ? '<b class="answer-mark">Đã chọn</b>' : ''}</button>`;
      }).join('')}</div>${s.mode === 'exam' && !finished ? '<p class="quiet">Chọn phương án để lưu. Bạn có thể đổi trước khi nộp; đáp án hiện sau khi nộp bài.</p>' : ''}<div class="question-actions">${btn('← Câu trước', 'previous', 'secondary', s.index === 0 ? 'disabled' : '')}<div>${s.mode === 'practice' && !show ? btn('Kiểm tra đáp án', 'check', '', !a ? 'disabled' : '') : ''}${s.index < s.items.length - 1 ? btn('Câu tiếp →', 'next', show || s.mode === 'exam' ? '' : 'secondary') : !finished ? btn(s.mode === 'exam' ? 'Nộp bài →' : 'Xem kết quả →', 'finish', s.mode === 'practice' && !show ? 'secondary' : '') : ''}</div></div>${show ? feedback(q, item, a) : ''}</section>
      <aside class="quiz-aside"><div class="panel question-map"><h2>${finished ? 'Bản đồ kết quả' : 'Tiến độ lượt này'}</h2><p>${s.mode === 'exam' && !finished ? `${answered} đã chọn` : `${graded} đã chấm`} / ${s.items.length} câu</p><div class="question-dots">${s.items.map((i, pos) => {
        const ans = s.answers[i.id], reveal = finished || s.mode === 'practice';
        const color = ans?.checked && reveal ? (ans.choice === questions[i.id].correct ? 'right' : 'incorrect') : ans ? 'chosen' : '';
        return `<button type="button" data-action="jump" data-index="${pos}" class="dot ${color} ${pos === s.index ? 'current' : ''}" aria-label="Câu ${pos + 1}${color === 'right' ? ', đúng' : color === 'incorrect' ? ', sai' : color === 'chosen' ? ', đã chọn' : ', chưa trả lời'}" ${pos === s.index ? 'aria-current="step"' : ''}>${pos + 1}</button>`;
      }).join('')}</div><div class="legend">${s.mode === 'exam' && !finished ? '<span><i class="chosen"></i>Đã chọn</span>' : '<span><i class="right"></i>Đúng</span><span><i class="incorrect"></i>Sai</span>'}<span><i></i>Chưa chấm</span></div></div><div class="aside-tip"><span>GỢI Ý ÔN TẬP</span><p>${finished || s.mode === 'practice' ? 'Đọc cả giải thích của phương án sai. Mở trang PDF khi cần xem ví dụ đầy đủ.' : 'Đừng vội đoán theo vị trí đáp án. Các phương án đã được trộn cho lượt làm này.'}</p></div><a href="#home" class="back-link">← Về tổng quan</a></aside></div>`;
  }
  function resultsPage() {
    const s = state.session; if (!s?.finishedAt) return heading('KẾT QUẢ', 'Bạn chưa nộp bài', '') + '<a class="btn" href="#quiz">Về bài đang làm</a>';
    const score = core.score(s, questions);
    return heading('NHÌN LẠI ĐỂ TIẾN BỘ', 'Kết quả lượt ôn', esc(s.title)) + `<section class="result-hero"><div class="score-ring" style="--score:${score.percent}%"><strong>${score.percent}<small>%</small></strong><span>trả lời đúng</span></div><div><h2>${score.percent === 100 ? 'Bạn đã làm đúng toàn bộ lượt này.' : 'Biết chỗ cần ôn là một bước tiến.'}</h2><p>Điểm tính trên toàn bộ ${score.total} câu. Câu chưa trả lời được tính riêng.</p><div class="result-counts"><span><b>${score.correct}</b> Đúng</span><span><b>${score.wrong}</b> Sai</span><span><b>${score.unanswered}</b> Chưa trả lời</span></div><div class="button-row">${btn('Xem lại toàn bộ bài', 'review')}${btn('Ôn câu sai & bỏ trống', 'retry-mistakes', 'secondary', score.correct === score.total ? 'disabled' : '')}</div></div></section><section class="panel"><h2>Theo từng phần kiến thức</h2><div class="breakdown">${Object.entries(score.chapters).map(([id, v]) => `<div><span><b>${esc(chapters[id].title)}</b><small>${v.correct}/${v.total} đúng · ${v.wrong} sai · ${v.unanswered} chưa trả lời</small></span><div class="breakdown-bar"><i style="width:${100 * v.correct / v.total}%"></i></div><a href="#chapter/${id}">Ôn bài ↗</a></div>`).join('')}</div></section><div class="button-row spaced"><a class="btn secondary" href="#home">← Về lộ trình</a><a class="btn secondary" href="#exam">Tạo bài tổng hợp mới</a></div>`;
  }
  function libraryPage() {
    return heading('CÓ NGUỒN ĐỂ KIỂM CHỨNG', 'Thư viện tài liệu', '14 PDF · 197 trang. Đây là toàn bộ nguồn của 120 câu hỏi trong ứng dụng.') + `<div class="info-note">Dẫn nguồn sử dụng thứ tự trang PDF, kể cả bìa. Tên bài theo tên file; bìa file bai4-javacardapis.pdf ghi “Bài 3”. Phần diễn giải sơ đồ được đánh dấu riêng, không trình bày như trích nguyên văn.</div><div class="document-grid">${bank.documents.map(d => `<a class="document-card" href="${pdfURL(d.id)}" target="_blank" rel="noopener"><span class="pdf-tag">PDF</span><h2>${esc(d.title)}</h2><small>${esc(d.file)}</small><div><span>${d.pages} trang</span><b>Mở tài liệu ↗</b></div></a>`).join('')}</div><section class="panel spaced"><h2>Phạm vi ôn tập</h2><p>Câu hỏi bám vào kiến thức trọng tâm, ví dụ mã và yêu cầu bài tập trong các PDF. Câu vận dụng có nêu giả thiết; ví dụ và giá trị trong giáo trình được giữ trong ngữ cảnh của ví dụ. Đây là ngân hàng tự ôn, không phải đề thi chính thức.</p><p>Một số văn bản trích từ PDF có chữ dính nhau. Bạn có thể mở đúng trang để đọc bản gốc. Các chỗ tài liệu không thống nhất không được dùng để tạo câu hỏi khẳng định một đáp án.</p><h2 class="spaced">Tiến độ cá nhân</h2><p>Chỉ lưu trên trình duyệt và địa chỉ web hiện tại. Không có tài khoản hay đồng bộ qua thiết bị. Xóa dữ liệu trình duyệt hoặc đổi địa chỉ mở web có thể làm mất tiến độ.</p>${btn('Xóa tiến độ trên trình duyệt này', 'reset', 'danger')}</section>`;
  }
  function render(focus = true) {
    const route = location.hash.slice(1) || 'home';
    drawNav();
    const views = { home, exam: examPage, wrong: wrongPage, quiz: quizPage, results: resultsPage, library: libraryPage };
    main.innerHTML = (route.startsWith('chapter/') ? chapterPage(route.split('/')[1]) : (views[route] || home)()) +
      (!storageOK ? '<p class="storage-warning" role="status">Không thể lưu tiến độ trên trình duyệt này. Bạn vẫn có thể làm bài trong phiên hiện tại.</p>' : '');
    document.title = (main.querySelector('h1')?.textContent.replace(/\s+/g, ' ') || 'Ôn tập') + ' · Smart Card';
    if (focus) { main.focus({ preventScroll: true }); window.scrollTo({ top: 0, behavior: 'instant' }); }
  }
  async function start(items, mode, title) {
    if (!items.length) return toast('Chưa có câu hỏi phù hợp.');
    if (state.session && !state.session.finishedAt && !await confirmAction('Bắt đầu lượt ôn mới?', 'Lượt đang làm sẽ được thay thế. Tiến độ những câu đã chấm vẫn được giữ.', 'Bắt đầu lượt mới')) return;
    state.session = core.createSession(items, mode, title); save(); go('quiz');
  }
  async function finish() {
    const s = state.session; if (!s || s.finishedAt) return;
    const pending = s.items.filter(i => !s.answers[i.id] || (s.mode === 'practice' && !s.answers[i.id].checked)).length;
    if (!await confirmAction(s.mode === 'exam' ? 'Nộp bài tổng hợp?' : 'Kết thúc lượt ôn?', pending ? `Còn ${pending} câu chưa ${s.mode === 'exam' ? 'trả lời' : 'chấm'}. Những câu đó được tính là chưa trả lời.` : 'Bạn sẽ xem điểm và giải thích cho toàn bộ câu hỏi.', 'Xem kết quả')) return;
    for (const item of s.items) {
      const a = s.answers[item.id];
      if (s.mode === 'exam' && a) a.checked = true;
      core.record(state.progress, questions[item.id], a);
    }
    s.finishedAt = Date.now();
    state.history.unshift({ title: s.title, percent: core.score(s, questions).percent, at: s.finishedAt });
    state.history = state.history.slice(0, 10); save(); go('results');
  }
  document.addEventListener('click', async event => {
    if (event.target.closest('.skip')) { event.preventDefault(); main.focus(); return; }
    const el = event.target.closest('[data-action]'); if (!el || el.disabled) return;
    const action = el.dataset.action, s = state.session;
    if (action === 'start-chapter') {
      const level = document.querySelector('input[name="level"]:checked').value;
      start(bank.questions.filter(q => q.chapter === el.dataset.id && (level === 'all' || q.level === Number(level))).sort((a, b) => a.level - b.level), 'practice', chapters[el.dataset.id].title + (level === 'all' ? ' · Tất cả mức độ' : ' · ' + levels[level]));
    } else if (action === 'start-exam') {
      const count = Number(document.querySelector('input[name="exam-count"]:checked').value);
      start(core.mixed(bank.questions, count), 'exam', `Tổng hợp ${count} câu`);
    } else if (action === 'start-wrong') start(wrongIDs().map(id => questions[id]).sort((a, b) => a.level - b.level), 'practice', 'Ôn lại câu sai');
    else if (action === 'reset') {
      if (await confirmAction('Xóa toàn bộ tiến độ?', 'Lịch sử, bài đang làm và các câu cần ôn trên trình duyệt này sẽ bị xóa.', 'Xóa tiến độ')) { state = emptyState(); save(); render(); toast('Đã xóa tiến độ.'); }
    } else if (s) {
      const q = questions[s.items[s.index].id];
      if (action === 'answer' && !s.finishedAt && !s.answers[q.id]?.checked) {
        s.answers[q.id] = { choice: Number(el.dataset.choice), checked: false }; save(); render(false);
        main.querySelector('.answer.selected')?.focus({ preventScroll: true });
      } else if (action === 'check' && !s.finishedAt && s.mode === 'practice' && s.answers[q.id]) {
        s.answers[q.id].checked = true; core.record(state.progress, q, s.answers[q.id]); save(); render(false);
        main.querySelector('.feedback-banner')?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
      } else if (['next', 'previous', 'jump'].includes(action)) {
        s.index = action === 'jump' ? Number(el.dataset.index) : s.index + (action === 'next' ? 1 : -1);
        s.index = Math.max(0, Math.min(s.items.length - 1, s.index)); save(); render();
      } else if (action === 'finish') finish();
      else if (action === 'review') { s.index = 0; save(); go('quiz'); }
      else if (action === 'retry-mistakes') start(s.items.map(i => questions[i.id]).filter(q => !s.answers[q.id]?.checked || s.answers[q.id].choice !== q.correct), 'practice', 'Ôn câu sai & bỏ trống');
    }
  });
  window.addEventListener('hashchange', () => render());
  render(false);
})();
