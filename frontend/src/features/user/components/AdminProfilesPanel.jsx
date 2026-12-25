import { useEffect, useState } from "react";
import { adminRequest } from "../../../core/api/adminApi";
import { validateUserProfile } from "../../card/lib/cardValidation";

const empty = {
  fullName: "",
  dateOfBirth: "",
  hometown: "",
  phone: "",
  email: "",
};
export default function AdminProfilesPanel({
  csrf,
  refreshKey,
  onNotice,
  onError,
  onIssue,
}) {
  const [profiles, setProfiles] = useState([]);
  const [form, setForm] = useState(empty);
  const [issued, setIssued] = useState(null);
  const [query, setQuery] = useState("");
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  async function load() {
    setLoading(true);
    try {
      const data = await adminRequest(
        "GET",
        "/api/admin/profiles",
        undefined,
        csrf,
      );
      setProfiles(data.profiles);
    } catch (e) {
      onError(e.message);
    } finally {
      setLoading(false);
    }
  }
  useEffect(() => {
    load();
  }, [csrf, refreshKey]);
  async function createProfile(e) {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    try {
      const data = await adminRequest(
        "POST",
        "/api/admin/profiles",
        validateUserProfile(form),
        csrf,
      );
      setForm(empty);
      setIssued({ profile: data.profile, ...data.credentials });
      onNotice(
        "Đã tạo hồ sơ và tài khoản. Bàn giao mật khẩu tạm để người dùng đổi khi đăng nhập lần đầu.",
      );
      await load();
    } catch (e) {
      onError(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function createAccount(profile) {
    if (busy) return;
    setBusy(true);
    try {
      const data = await adminRequest(
        "POST",
        `/api/admin/profiles/${profile.code}/account`,
        {},
        csrf,
      );
      setIssued({ profile: data.profile, ...data.credentials });
      onNotice("Đã tạo tài khoản và mật khẩu tạm.");
      await load();
    } catch (e) {
      onError(e.message);
    } finally {
      setBusy(false);
    }
  }
  const filtered = profiles.filter((p) =>
    [p.code, p.fullName, p.username].some((value) =>
      value?.toLowerCase().includes(query.toLowerCase()),
    ),
  );
  return (
    <div className="admin-virtual">
      <div className="admin-virtual-forms">
        <section className="admin-box">
          <h2>Tạo hồ sơ người dùng</h2>
          <p>
            Tạo hồ sơ kèm tài khoản và mật khẩu tạm tự động. Họ tên, quê quán
            tối đa 64 byte UTF-8 để ghi lên applet.
          </p>
          <form
            onSubmit={createProfile}
            onInvalid={(event) => {
              event.preventDefault();
              onError(
                event.target.id === "profile-phone"
                  ? "Số điện thoại cần đúng 10 chữ số."
                  : event.target.validationMessage,
              );
            }}
          >
            {[
              ["fullName", "Họ và tên", "text", true],
              ["dateOfBirth", "Ngày sinh", "date", false],
              ["hometown", "Quê quán", "text", false],
              ["phone", "Số điện thoại", "tel", false],
              ["email", "Email", "email", false],
            ].map(([key, label, type, required]) => (
              <div key={key}>
                <label htmlFor={`profile-${key}`}>
                  {label}
                  {required ? " *" : ""}
                </label>
                <input
                  id={`profile-${key}`}
                  type={type}
                  required={required}
                  disabled={busy}
                  value={form[key]}
                  maxLength={key === "phone" ? 10 : key === "email" ? 128 : 64}
                  minLength={key === "phone" ? 10 : undefined}
                  inputMode={key === "phone" ? "numeric" : undefined}
                  pattern={key === "phone" ? "[0-9]{10}" : undefined}
                  title={
                    key === "phone"
                      ? "Số điện thoại cần đúng 10 chữ số."
                      : undefined
                  }
                  onChange={(e) => setForm({ ...form, [key]: e.target.value })}
                />
              </div>
            ))}
            <button className="btn" disabled={busy || !form.fullName.trim()}>
              Tạo hồ sơ
            </button>
          </form>
        </section>
        <section className="admin-box">
          <h2>Bàn giao tài khoản</h2>
          <p>
            Tên đăng nhập và mật khẩu tạm được tự tạo cùng hồ sơ. Người dùng
            phải đổi mật khẩu trong lần đăng nhập đầu tiên; mật khẩu tài khoản
            khác PIN thẻ.
          </p>
          {issued ? (
            <div role="status" className="admin-profile-grid">
              <b>{issued.profile.fullName}</b>
              <span>
                Tên đăng nhập: <code>{issued.username}</code>
              </span>
              <span>
                Mật khẩu tạm:{" "}
                <code style={{ overflowWrap: "anywhere" }}>
                  {issued.temporaryPassword}
                </code>
              </span>
              <p>
                Chỉ hiển thị trong lần tạo này. Bàn giao riêng cho chủ tài khoản
                trước khi đóng; hệ thống không lưu mật khẩu rõ.
              </p>
              <button
                type="button"
                className="btn"
                disabled={busy}
                onClick={() => onIssue(issued.profile.code)}
              >
                Cấp / kiểm tra thẻ
              </button>
              <button
                type="button"
                className="btn ghost"
                onClick={() => setIssued(null)}
              >
                Đã bàn giao - ẩn mật khẩu
              </button>
            </div>
          ) : (
            <div className="admin-empty">
              Tạo hồ sơ để nhận tài khoản tự động. Hồ sơ cũ chưa có tài khoản có
              thể dùng nút “Tạo tài khoản” bên dưới.
            </div>
          )}
        </section>
      </div>
      <section className="admin-box">
        <div className="admin-section-heading">
          <div>
            <h2>Danh sách hồ sơ</h2>
            <small>
              Hồ sơ mới đã có tài khoản tự động; có thể cấp thẻ ngay sau khi bàn
              giao.
            </small>
          </div>
          <button
            className="btn sm ghost"
            onClick={load}
            disabled={busy || loading}
          >
            Làm mới
          </button>
        </div>
        <div className="admin-filters">
          <input
            aria-label="Tìm hồ sơ"
            placeholder="Tìm tên, mã hồ sơ hoặc tài khoản"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>
        <div className="admin-table-wrap">
          <table>
            <thead>
              <tr>
                <th>Mã hồ sơ</th>
                <th>Họ tên</th>
                <th>Ngày sinh</th>
                <th>Tài khoản</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan="5" className="admin-empty">
                    Đang tải hồ sơ…
                  </td>
                </tr>
              ) : filtered.length ? (
                filtered.map((profile) => (
                  <tr key={profile.code}>
                    <td>
                      <code>{profile.code}</code>
                    </td>
                    <td>{profile.fullName}</td>
                    <td>{profile.dateOfBirth || "—"}</td>
                    <td>
                      {profile.username || (
                        <span className="tag amber">Chưa có tài khoản</span>
                      )}
                    </td>
                    <td>
                      {profile.username ? (
                        <button
                          className="btn sm"
                          disabled={busy}
                          onClick={() => onIssue(profile.code)}
                        >
                          Cấp / kiểm tra thẻ
                        </button>
                      ) : (
                        <button
                          className="btn sm ghost"
                          disabled={busy}
                          onClick={() => createAccount(profile)}
                        >
                          Tạo tài khoản
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan="5" className="admin-empty">
                    Chưa có hồ sơ phù hợp.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
        <small>Hiển thị tối đa 500 hồ sơ gần nhất.</small>
      </section>
    </div>
  );
}
