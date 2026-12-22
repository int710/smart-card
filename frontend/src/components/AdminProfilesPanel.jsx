import { useEffect, useState } from "react";
import { adminRequest } from "../lib/adminApi";

const empty = { fullName: "", dateOfBirth: "", hometown: "", phone: "", email: "" };
export default function AdminProfilesPanel({ csrf, refreshKey, onNotice, onError, onIssue }) {
  const [profiles, setProfiles] = useState([]);
  const [form, setForm] = useState(empty);
  const [selected, setSelected] = useState(null);
  const [credentials, setCredentials] = useState({ username: "", password: "", confirm: "" });
  const [query, setQuery] = useState("");
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  async function load() {
    setLoading(true);
    try { const data = await adminRequest("GET", "/api/admin/profiles", undefined, csrf); setProfiles(data.profiles); }
    catch (e) { onError(e.message); }
    finally { setLoading(false); }
  }
  useEffect(() => { load(); }, [csrf, refreshKey]);
  async function createProfile(e) {
    e.preventDefault(); if (busy) return; setBusy(true);
    try { const data = await adminRequest("POST", "/api/admin/profiles", form, csrf); setForm(empty); setSelected(data.profile); onNotice("Đã tạo hồ sơ. Tiếp theo, tạo tài khoản đăng nhập cho người dùng."); await load(); }
    catch (e) { onError(e.message); } finally { setBusy(false); }
  }
  async function createAccount(e) {
    e.preventDefault(); if (busy) return;
    if (credentials.password !== credentials.confirm) return onError("Mật khẩu xác nhận không khớp.");
    setBusy(true);
    try { await adminRequest("POST", `/api/admin/profiles/${selected.code}/account`, { username: credentials.username, password: credentials.password }, csrf); setCredentials({ username: "", password: "", confirm: "" }); setSelected(null); onNotice("Đã tạo tài khoản. Có thể đăng nhập mục Tài khoản của tôi và tiến hành cấp thẻ cho hồ sơ."); await load(); }
    catch (e) { onError(e.message); } finally { setBusy(false); }
  }
  const filtered = profiles.filter(p => [p.code, p.fullName, p.username].some(value => value?.toLowerCase().includes(query.toLowerCase())));
  return <div className="admin-virtual">
    <div className="admin-virtual-forms">
      <section className="admin-box"><h2>Tạo hồ sơ người dùng</h2><p>Hồ sơ được tạo trước tài khoản và thẻ. Họ tên, quê quán tối đa 64 byte UTF-8 để ghi lên applet.</p>
        <form onSubmit={createProfile}>{[["fullName", "Họ và tên", "text", true], ["dateOfBirth", "Ngày sinh", "date", false], ["hometown", "Quê quán", "text", false], ["phone", "Số điện thoại", "tel", false], ["email", "Email", "email", false]].map(([key, label, type, required]) => <div key={key}><label htmlFor={`profile-${key}`}>{label}{required ? " *" : ""}</label><input id={`profile-${key}`} type={type} required={required} disabled={busy} value={form[key]} maxLength={key === "email" ? 128 : 64} onChange={e => setForm({ ...form, [key]: e.target.value })} /></div>)}<button className="btn" disabled={busy || !form.fullName.trim()}>Tạo hồ sơ</button></form>
      </section>
      <section className="admin-box"><h2>Tài khoản đăng nhập</h2><p>Tài khoản dùng để xem hồ sơ, thẻ và biến động số dư trên web hoặc ứng dụng Android. Mật khẩu tài khoản độc lập với PIN trên thẻ.</p>
        {selected && !selected.username ? <form onSubmit={createAccount}><b>{selected.fullName}</b><small>{selected.code}</small><div><label htmlFor="new-username">Tên đăng nhập *</label><input id="new-username" autoComplete="off" required minLength={3} maxLength={64} disabled={busy} value={credentials.username} onChange={e => setCredentials({ ...credentials, username: e.target.value })} /></div><div><label htmlFor="new-password">Mật khẩu (10–128 ký tự) *</label><input id="new-password" type="password" autoComplete="new-password" required minLength={10} maxLength={128} disabled={busy} value={credentials.password} onChange={e => setCredentials({ ...credentials, password: e.target.value })} /></div><div><label htmlFor="confirm-password">Xác nhận mật khẩu *</label><input id="confirm-password" type="password" autoComplete="new-password" required disabled={busy} value={credentials.confirm} onChange={e => setCredentials({ ...credentials, confirm: e.target.value })} /></div><button className="btn" disabled={busy}>Tạo tài khoản cho hồ sơ</button><button type="button" className="btn ghost" disabled={busy} onClick={() => { setSelected(null); setCredentials({ username: "", password: "", confirm: "" }); }}>Hủy</button></form> : <div className="admin-empty">Chọn “Tạo tài khoản” tại hồ sơ bên dưới.</div>}
      </section>
    </div>
    <section className="admin-box"><div className="admin-section-heading"><div><h2>Danh sách hồ sơ</h2><small>Tạo tài khoản cho hồ sơ trước khi cấp phát smart card.</small></div><button className="btn sm ghost" onClick={load} disabled={busy || loading}>Làm mới</button></div><div className="admin-filters"><input aria-label="Tìm hồ sơ" placeholder="Tìm tên, mã hồ sơ hoặc tài khoản" value={query} onChange={e => setQuery(e.target.value)} /></div><div className="admin-table-wrap"><table><thead><tr><th>Mã hồ sơ</th><th>Họ tên</th><th>Ngày sinh</th><th>Tài khoản</th><th>Thao tác</th></tr></thead><tbody>{loading ? <tr><td colSpan="5" className="admin-empty">Đang tải hồ sơ…</td></tr> : filtered.length ? filtered.map(profile => <tr key={profile.code}><td><code>{profile.code}</code></td><td>{profile.fullName}</td><td>{profile.dateOfBirth || "—"}</td><td>{profile.username || <span className="tag amber">Chưa có tài khoản</span>}</td><td>{profile.username ? <button className="btn sm" disabled={busy} onClick={() => onIssue(profile.code)}>Cấp / kiểm tra thẻ</button> : <button className="btn sm ghost" disabled={busy} onClick={() => { setSelected(profile); setCredentials({ username: "", password: "", confirm: "" }); }}>Tạo tài khoản</button>}</td></tr>) : <tr><td colSpan="5" className="admin-empty">Chưa có hồ sơ phù hợp.</td></tr>}</tbody></table></div><small>Hiển thị tối đa 500 hồ sơ gần nhất.</small></section>
  </div>;
}
