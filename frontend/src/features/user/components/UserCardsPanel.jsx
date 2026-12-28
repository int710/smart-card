import { useEffect, useState } from "react";
import { userRequest, USER_SESSION_KEY } from "../../../core/api/userApi";
import { vnd } from "../../../core/formatters";

const states = {
  PERSONALIZING: "Đang cấp phát",
  ISSUED_INACTIVE: "Chờ kích hoạt",
  ACTIVE: "Đang hoạt động",
  LOCKED: "Đã khóa quản trị",
  REVOKED: "Đã thu hồi",
};
const operations = {
  TOPUP: "Nạp tiền",
  PAYMENT: "Thanh toán",
  RENTAL_START: "Phí gửi đồ",
  RENTAL_END: "Phí lấy đồ",
  PIN_CREATE: "Kích hoạt thẻ",
  PIN_CHANGE: "Đổi PIN",
  PROFILE_WRITE: "Cập nhật hồ sơ",
  PHOTO_WRITE: "Cập nhật ảnh",
  ADMIN_RESET_PIN: "Quản trị: phục hồi PIN",
  ADMIN_LOCK: "Quản trị: khóa thẻ",
  ADMIN_UNLOCK: "Quản trị: mở khóa",
  ADMIN_REVOKE: "Quản trị: thu hồi",
  ADMIN_RESTORE: "Quản trị: khôi phục",
};
function initialToken() {
  try {
    return sessionStorage.getItem(USER_SESSION_KEY) || "";
  } catch {
    return "";
  }
}
export default function UserCardsPanel({ onOpenCard, locker }) {
  const [token, setToken] = useState(initialToken),
    [profile, setProfile] = useState(null);
  const [username, setUsername] = useState(""),
    [password, setPassword] = useState("");
  const [passwordForm, setPasswordForm] = useState({
    current: "",
    next: "",
    confirmation: "",
  });
  const [cards, setCards] = useState([]),
    [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false),
    [loading, setLoading] = useState(false);
  const [selected, setSelected] = useState(""),
    [statement, setStatement] = useState(null),
    [page, setPage] = useState(0);

  const [reload, setReload] = useState(0);
  function clearSession() {
    setToken("");
    setProfile(null);
    setCards([]);
    setSelected("");
    setStatement(null);
    setPasswordForm({ current: "", next: "", confirmation: "" });
    try {
      sessionStorage.removeItem(USER_SESSION_KEY);
    } catch {
      /* Memory session still clears. */
    }
  }
  function fail(e) {
    setMessage(e.message);
    if (e.status === 401) clearSession();
  }
  useEffect(() => {
    if (!token) return;
    let active = true;
    setLoading(true);
    setMessage("");
    userRequest("GET", "/api/user/me", undefined, token)
      .then(async (user) => {
        if (!active) return;
        setProfile(user.profile);
        if (user.profile.passwordChangeRequired) {
          setCards([]);
          return;
        }
        const result = await userRequest(
          "GET",
          "/api/user/cards",
          undefined,
          token,
        );
        if (active) {
          setCards(result.cards);
        }
      })
      .catch((e) => {
        if (active) fail(e);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [token, reload]);
  useEffect(() => {
    if (!token || !selected) return;
    let active = true;
    setStatement(null);
    userRequest(
      "GET",
      `/api/user/cards/${encodeURIComponent(selected)}/operations?page=${page}&size=10`,
      undefined,
      token,
    )
      .then((data) => {
        if (active) setStatement(data);
      })
      .catch((e) => {
        if (active) fail(e);
      });
    return () => {
      active = false;
    };
  }, [token, selected, page, reload]);
  async function login(e) {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    setMessage("");
    try {
      const data = await userRequest("POST", "/api/user/auth/login", {
        username,
        password,
      });
      try {
        sessionStorage.setItem(USER_SESSION_KEY, data.accessToken);
      } catch {
        /* Use in-memory token if storage is unavailable. */
      }
      setToken(data.accessToken);
      setProfile(data.profile);
      setPassword("");
    } catch (e) {
      fail(e);
    } finally {
      setBusy(false);
    }
  }
  async function logout() {
    setBusy(true);
    try {
      await userRequest("POST", "/api/user/auth/logout", {}, token);
      clearSession();
      setMessage("");
    } catch (e) {
      fail(e);
    } finally {
      setBusy(false);
    }
  }
  async function changePassword(e) {
    e.preventDefault();
    if (busy) return;
    if (passwordForm.next !== passwordForm.confirmation)
      return setMessage("Mật khẩu xác nhận không khớp.");
    setBusy(true);
    setMessage("");
    try {
      const data = await userRequest(
        "POST",
        "/api/user/auth/change-password",
        {
          currentPassword: passwordForm.current,
          newPassword: passwordForm.next,
        },
        token,
      );
      try {
        sessionStorage.setItem(USER_SESSION_KEY, data.accessToken);
      } catch {
        /* In-memory session. */
      }
      setToken(data.accessToken);
      setProfile(data.profile);
      setPasswordForm({ current: "", next: "", confirmation: "" });
    } catch (e) {
      fail(e);
    } finally {
      setBusy(false);
    }
  }
  function activate(cardId) {
    locker.requestPin({
      mode: "activate",
      cardId,
      title: "Kích hoạt thẻ",
      description: "Quét đúng thẻ và dùng mã kích hoạt do quản trị viên cấp.",
      onConfirm: async (payload) => {
        await userRequest(
          "POST",
          `/api/user/cards/${encodeURIComponent(cardId)}/activate`,
          payload,
          token,
        );
        await locker.refreshCard();
        setReload((value) => value + 1);
      },
    });
  }
  if (!token)
    return (
      <div className="pane on">
        <section className="box">
          <h3>Đăng nhập tài khoản người dùng</h3>
          <p className="sub">
            Tài khoản được quản trị viên tạo sau khi lập hồ sơ. Mật khẩu tài
            khoản khác với PIN thẻ.
          </p>
          {message && (
            <p className="msg" role="alert">
              {message}
            </p>
          )}
          <form onSubmit={login}>
            <label htmlFor="user-login-name">Tên đăng nhập</label>
            <input
              id="user-login-name"
              type="text"
              autoComplete="username"
              required
              maxLength={64}
              disabled={busy}
              value={username}
              onChange={(e) => setUsername(e.target.value)}
            />
            <label htmlFor="user-login-password">Mật khẩu tài khoản</label>
            <input
              id="user-login-password"
              type="password"
              autoComplete="current-password"
              required
              maxLength={128}
              disabled={busy}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
            <button className="btn w" style={{ marginTop: 12 }} disabled={busy}>
              {busy ? "Đang đăng nhập…" : "Đăng nhập"}
            </button>
          </form>
        </section>
      </div>
    );
  if (profile?.passwordChangeRequired)
    return (
      <div className="pane on">
        <section className="box">
          <h3>Đổi mật khẩu lần đầu</h3>
          <p>
            Tài khoản {profile.username}: thay mật khẩu tạm trước khi sử dụng.
            Mật khẩu này khác PIN thẻ.
          </p>
          {message && (
            <p role="alert" className="msg">
              {message}
            </p>
          )}
          <form onSubmit={changePassword}>
            {[
              ["current", "Mật khẩu tạm"],
              ["next", "Mật khẩu mới (10–128 ký tự)"],
              ["confirmation", "Nhập lại mật khẩu mới"],
            ].map(([key, label]) => (
              <div key={key}>
                <label htmlFor={`user-password-${key}`}>{label}</label>
                <input
                  id={`user-password-${key}`}
                  type="password"
                  required
                  maxLength={128}
                  minLength={key === "current" ? undefined : 10}
                  autoComplete={
                    key === "current" ? "current-password" : "new-password"
                  }
                  disabled={busy}
                  value={passwordForm[key]}
                  onChange={(e) =>
                    setPasswordForm({ ...passwordForm, [key]: e.target.value })
                  }
                />
              </div>
            ))}
            <button className="btn" disabled={busy}>
              {busy ? "Đang đổi mật khẩu…" : "Đổi mật khẩu và tiếp tục"}
            </button>
            <button
              type="button"
              className="btn ghost"
              disabled={busy}
              onClick={logout}
            >
              Đăng xuất
            </button>
          </form>
        </section>
      </div>
    );
  return (
    <div className="pane on">
      <section className="box">
        <div className="kbar">
          <h3>{profile?.fullName || "Tài khoản của tôi"}</h3>
          <button className="btn sm ghost" disabled={busy} onClick={logout}>
            Đăng xuất
          </button>
        </div>
        <small>
          {profile?.username} · {profile?.code}
        </small>
        <p className="sub">
          Số dư hiển thị là bản đồng bộ gần nhất. Smart card quyết định số dư và
          xác thực PIN khi giao dịch.
        </p>
        <button
          className="btn sm ghost"
          disabled={loading || busy}
          style={{ marginTop: 10 }}
          onClick={() => setReload((value) => value + 1)}
        >
          Tải lại dữ liệu
        </button>
        {message && (
          <p className="msg" role="alert">
            {message}
          </p>
        )}
      </section>
      {loading ? (
        <section className="box" role="status">
          Đang tải dữ liệu…
        </section>
      ) : cards.length === 0 ? (
        <section className="box">
          Hồ sơ chưa có thẻ được cấp phát. Liên hệ quản trị viên để cấp thẻ
          xuống applet.
        </section>
      ) : (
        cards.map((card) => (
          <section className="box" key={card.cardId}>
            <div className="kbar">
              <h3>Thẻ {card.cardId}</h3>
              <span className="tag">
                {states[card.lifecycleStatus] || card.lifecycleStatus}
              </span>
            </div>
            <div className="g3">
              <div>
                <small>Số dư đã đồng bộ</small>
                <b>
                  {card.balance == null ? "Chưa có dữ liệu" : vnd(card.balance)}
                </b>
              </div>
              <div>
                <small>Đồng bộ gần nhất</small>
                <b>
                  {card.lastSyncedAt
                    ? new Date(card.lastSyncedAt).toLocaleString("vi-VN")
                    : "Chưa đồng bộ"}
                </b>
              </div>
            </div>
            {card.lifecycleStatus === "ISSUED_INACTIVE" && (
              <button
                type="button"
                className="btn"
                style={{ marginTop: 12 }}
                disabled={busy}
                onClick={() => activate(card.cardId)}
              >
                Quét thẻ & kích hoạt PIN
              </button>
            )}
            <p className="sub account-card-notice">
              Thông tin hồ sơ tài khoản được quản lý riêng. Để sửa thông tin
              trên chip, quét đúng thẻ và xác minh PIN trong mục Thông tin thẻ.
            </p>
            <button className="btn sm ghost" onClick={onOpenCard}>
              Mở thông tin thẻ →
            </button>
            <button
              className="btn sm ghost"
              style={{ marginTop: 12 }}
              onClick={() => {
                setSelected(card.cardId);
                setPage(0);
              }}
            >
              Xem biến động số dư
            </button>
            {selected === card.cardId && (
              <div style={{ overflowX: "auto", marginTop: 12 }}>
                <h3>Lịch sử giao dịch đã ghi nhận</h3>
                {!statement ? (
                  <small>Đang tải lịch sử…</small>
                ) : (
                  <>
                    <table>
                      <thead>
                        <tr>
                          <th>Thời gian</th>
                          <th>Loại / trạng thái</th>
                          <th>Số tiền</th>
                          <th>Số dư trước → sau</th>
                        </tr>
                      </thead>
                      <tbody>
                        {statement.content.length ? (
                          statement.content.map((item) => (
                            <tr key={item.id}>
                              <td>
                                {new Date(item.createdAt).toLocaleString(
                                  "vi-VN",
                                )}
                              </td>
                              <td>
                                {operations[item.type] || item.type}
                                <br />
                                <small>{item.status}</small>
                              </td>
                              <td>
                                {item.amount == null ? "—" : vnd(item.amount)}
                              </td>
                              <td>
                                {item.beforeBalance == null
                                  ? "—"
                                  : vnd(item.beforeBalance)}{" "}
                                →{" "}
                                {item.afterBalance == null
                                  ? "Chưa đối soát"
                                  : vnd(item.afterBalance)}
                              </td>
                            </tr>
                          ))
                        ) : (
                          <tr>
                            <td colSpan="4">Chưa có giao dịch.</td>
                          </tr>
                        )}
                      </tbody>
                    </table>
                    <div className="btns">
                      <button
                        className="btn sm ghost"
                        disabled={page === 0}
                        onClick={() => setPage((value) => value - 1)}
                      >
                        Trước
                      </button>
                      <small>
                        Trang {page + 1}/{Math.max(1, statement.totalPages)}
                      </small>
                      <button
                        className="btn sm ghost"
                        disabled={page + 1 >= statement.totalPages}
                        onClick={() => setPage((value) => value + 1)}
                      >
                        Sau
                      </button>
                    </div>
                  </>
                )}
              </div>
            )}
          </section>
        ))
      )}
    </div>
  );
}
