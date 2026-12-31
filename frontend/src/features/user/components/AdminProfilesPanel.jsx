import { useEffect, useState } from "react";
import { adminRequest } from "../../../core/api/adminApi";
import { useAdminDetail } from "../../../core/api/useAdminDetail";
import SyncedCardProfile from "../../card/components/SyncedCardProfile";
import { validateUserProfile } from "../../card/lib/cardValidation";

const empty = {
  fullName: "",
  dateOfBirth: "",
  hometown: "",
  phone: "",
  email: "",
};
const fields = [
  ["fullName", "Họ và tên", "text", true],
  ["dateOfBirth", "Ngày sinh", "date", false],
  ["hometown", "Quê quán", "text", false],
  ["phone", "Số điện thoại", "tel", false],
  ["email", "Email", "email", false],
];
export default function AdminProfilesPanel({
  csrf,
  refreshKey,
  onNotice,
  onError,
  onIssue,
}) {
  const [profiles, setProfiles] = useState([]);
  const [form, setForm] = useState(empty);
  const [editing, setEditing] = useState(null);
  const [selectedCode, setSelectedCode] = useState(null);
  const detail = useAdminDetail(
    selectedCode
      ? `/api/admin/profiles/${encodeURIComponent(selectedCode)}`
      : null,
    csrf,
    profiles,
    onError,
  );
  const details = detail?.profile;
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
  function cancelEdit() {
    setEditing(null);
    setForm(empty);
  }
  async function editProfile(profile) {
    if (busy) return;
    setBusy(true);
    try {
      const data = await adminRequest(
        "GET",
        `/api/admin/profiles/${encodeURIComponent(profile.code)}`,
        undefined,
        csrf,
      );
      setSelectedCode(data.profile.code);
      setEditing(data.profile.code);
      setForm(
        Object.fromEntries(
          Object.keys(empty).map((key) => [key, data.profile[key] || ""]),
        ),
      );
    } catch (e) {
      onError(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function saveProfile(e) {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    try {
      const data = await adminRequest(
        editing ? "PUT" : "POST",
        editing
          ? `/api/admin/profiles/${encodeURIComponent(editing)}`
          : "/api/admin/profiles",
        validateUserProfile(form),
        csrf,
      );
      if (editing) {
        setSelectedCode(data.profile.code);
        setIssued((current) =>
          current?.profile.code === editing
            ? { ...current, profile: data.profile }
            : current,
        );
        onNotice("Đã cập nhật hồ sơ. Tên đăng nhập được giữ nguyên.");
      } else {
        setIssued({ profile: data.profile, ...data.credentials });
        onNotice(
          "Đã tạo hồ sơ và tài khoản. Bàn giao mật khẩu tạm để người dùng đổi khi đăng nhập lần đầu.",
        );
      }
      cancelEdit();
      await load();
    } catch (e) {
      onError(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function deleteProfile(profile) {
    if (
      busy ||
      !window.confirm(
        `Xóa hồ sơ “${profile.fullName}” (${profile.code}) và vô hiệu hóa tài khoản đăng nhập? Phải thu hồi tất cả thẻ trước khi xóa. Lịch sử thẻ và giao dịch vẫn được giữ lại.`,
      )
    )
      return;
    setBusy(true);
    try {
      await adminRequest(
        "DELETE",
        `/api/admin/profiles/${encodeURIComponent(profile.code)}`,
        undefined,
        csrf,
      );
      if (editing === profile.code) cancelEdit();
      setSelectedCode((current) => (current === profile.code ? null : current));
      setIssued((current) =>
        current?.profile.code === profile.code ? null : current,
      );
      onNotice(
        "Đã xóa hồ sơ, vô hiệu hóa tài khoản và thu hồi các phiên đăng nhập. Lịch sử được giữ lại.",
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
  async function resetPassword(profile) {
    if (
      busy ||
      !window.confirm(
        `Cấp lại mật khẩu tạm cho tài khoản “${profile.username}” của ${profile.fullName} (${profile.code})? Mật khẩu cũ và mọi phiên đăng nhập sẽ hết hiệu lực. Người dùng phải đổi mật khẩu khi đăng nhập lại.`,
      )
    )
      return;
    setBusy(true);
    setIssued((current) =>
      current?.profile.code === profile.code ? null : current,
    );
    try {
      const data = await adminRequest(
        "POST",
        `/api/admin/profiles/${encodeURIComponent(profile.code)}/reset-password`,
        {},
        csrf,
      );
      setIssued({ profile: data.profile, ...data.credentials });
      onNotice(
        "Đã cấp lại mật khẩu tạm và thu hồi các phiên cũ. Bàn giao mật khẩu mới cho người dùng.",
      );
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
          <h2>{editing ? "Sửa hồ sơ người dùng" : "Tạo hồ sơ người dùng"}</h2>
          <p>
            {editing
              ? `Đang sửa hồ sơ ${editing}. Tên đăng nhập giữ nguyên. Thông tin trên thẻ đã cấp được giữ theo lần cấp phát; sửa hồ sơ không ghi lại thẻ.`
              : "Tạo hồ sơ kèm tài khoản và mật khẩu tạm tự động theo họ tên."}{" "}
            Họ tên, quê quán tối đa 64 byte UTF-8.
          </p>
          <form
            onSubmit={saveProfile}
            onInvalid={(event) => {
              event.preventDefault();
              onError(
                event.target.id === "profile-phone"
                  ? "Số điện thoại cần đúng 10 chữ số."
                  : event.target.validationMessage,
              );
            }}
          >
            {fields.map(([key, label, type, required]) => (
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
                  maxLength={
                    key === "phone" ? 10 : key === "dateOfBirth" ? 10 : 64
                  }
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
            <div className="admin-profile-actions">
              <button className="btn" disabled={busy || !form.fullName.trim()}>
                {editing ? "Lưu thay đổi" : "Tạo hồ sơ"}
              </button>
              {editing && (
                <button
                  type="button"
                  className="btn ghost"
                  disabled={busy}
                  onClick={cancelEdit}
                >
                  Hủy sửa
                </button>
              )}
            </div>
          </form>
        </section>
        <section className="admin-box">
          <h2>Bàn giao tài khoản</h2>
          <p>
            Tài khoản được tự tạo cùng hồ sơ. Khi quên hoặc chưa bàn giao mật
            khẩu, chọn “Cấp lại mật khẩu” trong danh sách để nhận mật khẩu tạm
            mới. Người dùng phải đổi mật khẩu sau khi đăng nhập; mật khẩu tài
            khoản khác PIN thẻ.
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
                Chỉ hiển thị ngay sau khi tạo hoặc cấp lại. Bàn giao riêng cho
                chủ tài khoản trước khi đóng; hệ thống không lưu mật khẩu rõ.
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
              thể dùng nút “Tạo tài khoản” bên dưới. Nếu mất mật khẩu, chọn “Cấp
              lại mật khẩu”.
            </div>
          )}
        </section>
      </div>
      {details && (
        <section className="admin-box" aria-labelledby="profile-details-title">
          <div className="admin-section-heading">
            <h2 id="profile-details-title">Hồ sơ tài khoản</h2>
            <button
              className="btn sm ghost"
              onClick={() => setSelectedCode(null)}
            >
              Đóng chi tiết
            </button>
          </div>
          <div className="admin-profile-grid">
            {[
              ["code", "Mã hồ sơ"],
              ...fields,
              ["username", "Tên đăng nhập"],
            ].map(([key, label]) => (
              <span key={key}>
                {label}
                <b>{details[key] || "—"}</b>
              </span>
            ))}
          </div>
          {detail.cards
            ?.filter((card) => !card.deletedAt)
            .map((card) => (
              <div key={card.cardId}>
                <h3 className="admin-subheading">
                  Thông tin thẻ đã đồng bộ · {card.cardId}
                  {card.lifecycleStatus === "REVOKED" && " (đã thu hồi)"}
                </h3>
                <SyncedCardProfile card={card} />
              </div>
            ))}
        </section>
      )}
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
                      <div className="admin-profile-actions">
                        <button
                          className="btn sm ghost"
                          disabled={busy}
                          onClick={() => setSelectedCode(profile.code)}
                        >
                          Chi tiết
                        </button>
                        <button
                          className="btn sm ghost"
                          disabled={busy}
                          onClick={() => editProfile(profile)}
                        >
                          Sửa
                        </button>
                        <button
                          className="btn sm red"
                          disabled={busy}
                          onClick={() => deleteProfile(profile)}
                        >
                          Xóa
                        </button>
                        {profile.username ? (
                          <>
                            <button
                              className="btn sm ghost"
                              disabled={busy}
                              onClick={() => resetPassword(profile)}
                            >
                              Cấp lại mật khẩu
                            </button>
                            <button
                              className="btn sm"
                              disabled={busy}
                              onClick={() => onIssue(profile.code)}
                            >
                              Cấp / kiểm tra thẻ
                            </button>
                          </>
                        ) : (
                          <button
                            className="btn sm ghost"
                            disabled={busy}
                            onClick={() => createAccount(profile)}
                          >
                            Tạo tài khoản
                          </button>
                        )}
                      </div>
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
