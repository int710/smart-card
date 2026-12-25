import CardPinStatus from "../../card/components/CardPinStatus";
import { useEffect, useState } from "react";
import { adminRequest } from "../../../core/api/adminApi";
import { vnd } from "../../../core/formatters";
import Icon from "../../../core/ui/Icon";
import Toast from "../../../core/ui/Toast";
import AdminOverview from "../components/AdminOverview";
import AdminProfilesPanel from "../../user/components/AdminProfilesPanel";
import AdminSystemPanel from "../components/AdminSystemPanel";
import AdminTopups from "../../payment/components/AdminTopups";
import AdminCardsPanel from "../../card/components/AdminCardsPanel";
import "../styles/admin.css";

const pageSize = 20;
const sections = [
  ["overview", "Tổng quan", "grid", "Theo dõi và quản lý hoạt động hệ thống."],
  [
    "lockers",
    "Cấu hình tủ",
    "locker",
    "Quản lý kích cỡ và biểu phí cho từng ngăn tủ.",
  ],
  [
    "rentals",
    "Lịch sử thuê",
    "history",
    "Tra cứu, đối chiếu và theo dõi các lượt thuê tủ.",
  ],
  [
    "users",
    "Hồ sơ người dùng",
    "user",
    "Tạo hồ sơ, tài khoản và chuẩn bị cấp smart card cho người dùng.",
  ],
  [
    "cards",
    "Lưu trữ thẻ",
    "card",
    "Tra cứu hồ sơ, số dư và lịch sử giao dịch thẻ.",
  ],
  [
    "virtual-cards",
    "Cấp phát thẻ",
    "shield",
    "Cấp thẻ xuống applet cho hồ sơ người dùng đã có tài khoản.",
  ],
  [
    "operations",
    "Mô phỏng hệ thống",
    "clock",
    "Điều khiển đồng hồ mô phỏng và đặt lại trạng thái tủ.",
  ],
  [
    "topups",
    "Nạp ZaloPay",
    "history",
    "Tra cứu thanh toán và trạng thái nhận tiền vào thẻ.",
  ],
];

function dateTime(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString("vi-VN");
}

function Pager({ result, onPage, loading = false }) {
  if (!result || result.totalPages < 2) return null;
  return (
    <div className="admin-pager">
      <button
        className="btn sm ghost"
        disabled={loading || result.page === 0}
        onClick={() => onPage(result.page - 1)}
      >
        Trước
      </button>
      <small>
        Trang {result.page + 1}/{result.totalPages} · {result.totalElements} bản
        ghi
      </small>
      <button
        className="btn sm ghost"
        disabled={loading || result.page + 1 >= result.totalPages}
        onClick={() => onPage(result.page + 1)}
      >
        Sau
      </button>
    </div>
  );
}

function StatusTag({ value }) {
  const styles = {
    ACTIVE: "green",
    COMPLETED: "white",
    PAYMENT_PENDING: "amber",
    RETRIEVAL_PENDING: "amber",
    CANCELLED: "red",
    PENDING: "amber",
    SUCCEEDED: "green",
    FAILED: "red",
    UNKNOWN: "red",
  };
  const labels = {
    ACTIVE: "Đang thuê",
    COMPLETED: "Đã hoàn tất",
    PAYMENT_PENDING: "Chờ thanh toán",
    RETRIEVAL_PENDING: "Chờ lấy đồ",
    CANCELLED: "Đã hủy",
    PENDING: "Đang xử lý",
    SUCCEEDED: "Thành công",
    FAILED: "Thất bại",
    UNKNOWN: "Chưa đối soát",
  };
  return (
    <span className={`tag ${styles[value] || "white"}`}>
      {labels[value] || value}
    </span>
  );
}

export default function AdminPage() {
  const [issueProfile, setIssueProfile] = useState("");
  const [authenticated, setAuthenticated] = useState(false);
  const [checking, setChecking] = useState(true);
  const [csrf, setCsrf] = useState("");
  const [password, setPassword] = useState("");
  const [loginRetryAt, setLoginRetryAt] = useState(0);
  const [loginRetrySeconds, setLoginRetrySeconds] = useState(0);
  const [section, setSection] = useState(
    () =>
      sections.find(([id]) => id === window.location.hash.slice(1))?.[0] ||
      "overview",
  );
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  useEffect(() => {
    if (!error && !notice) return;
    const timer = window.setTimeout(() => {
      setError("");
      setNotice("");
    }, 6000);
    return () => window.clearTimeout(timer);
  }, [error, notice]);
  const [reload, setReload] = useState(0);
  const [summary, setSummary] = useState(null);
  const [lockers, setLockers] = useState([]);
  const [rentals, setRentals] = useState(null);
  const [rentalPage, setRentalPage] = useState(0);
  const [rentalFilters, setRentalFilters] = useState({
    status: "",
    cardId: "",
    lockerId: "",
  });
  const [appliedRentalFilters, setAppliedRentalFilters] =
    useState(rentalFilters);
  const [cards, setCards] = useState(null);
  const [cardPage, setCardPage] = useState(0);
  const [cardQuery, setCardQuery] = useState("");
  const [appliedCardQuery, setAppliedCardQuery] = useState("");
  const [syncPin, setSyncPin] = useState("");
  const [selectedCard, setSelectedCard] = useState("");
  const [cardDetail, setCardDetail] = useState(null);
  const [detailPage, setDetailPage] = useState(0);
  const [loading, setLoading] = useState(false);
  const [listLoading, setListLoading] = useState(false);
  const [detailLoading, setDetailLoading] = useState(false);
  const [lastUpdated, setLastUpdated] = useState(null);
  const [savedLockers, setSavedLockers] = useState([]);
  const [savingLocker, setSavingLocker] = useState(null);
  const currentSection = sections.find(([id]) => id === section) || sections[0];
  const dirty = lockers.some((item) => {
    const saved = savedLockers.find((value) => value.id === item.id);
    return (
      saved &&
      (saved.size !== item.size || Number(saved.rate) !== Number(item.rate))
    );
  });

  useEffect(() => {
    if (!loginRetryAt) return;
    const update = () => {
      const seconds = Math.max(
        0,
        Math.ceil((loginRetryAt - Date.now()) / 1000),
      );
      setLoginRetrySeconds(seconds);
      if (!seconds) {
        setLoginRetryAt(0);
        setError("");
      }
    };
    update();
    const timer = setInterval(update, 1000);
    return () => clearInterval(timer);
  }, [loginRetryAt]);

  useEffect(() => {
    if (!dirty) return;
    const preventLoss = (event) => {
      event.preventDefault();
      event.returnValue = "";
    };
    window.addEventListener("beforeunload", preventLoss);
    return () => window.removeEventListener("beforeunload", preventLoss);
  }, [dirty]);

  useEffect(() => {
    window.history.replaceState(
      null,
      "",
      `${window.location.pathname}${window.location.search}#${section}`,
    );
  }, [section]);

  useEffect(() => {
    const expire = () => {
      setAuthenticated(false);
      setCsrf("");
      setSummary(null);
      setLockers([]);
      setSavedLockers([]);
      setCards(null);
      setRentals(null);
      setSelectedCard("");
      setCardDetail(null);
      setSyncPin("");
      setNotice("");
      setError("Phiên quản trị đã hết hạn. Vui lòng đăng nhập lại.");
    };
    window.addEventListener("admin-session-expired", expire);
    return () => window.removeEventListener("admin-session-expired", expire);
  }, []);

  function navigate(next) {
    if (busy) return;
    if (
      dirty &&
      !window.confirm(
        "Bạn có thay đổi cấu hình chưa lưu. Bỏ thay đổi và chuyển trang?",
      )
    )
      return;
    setLockers(savedLockers);
    setSection(next);
    setNotice("");
    setError("");
  }

  useEffect(() => {
    document.title = `${authenticated ? currentSection[1] : "Đăng nhập"} · Smart Locker Admin`;
  }, [authenticated, section]);

  useEffect(() => {
    let active = true;
    adminRequest("GET", "/api/admin/auth/session")
      .then((data) => {
        if (!active) return;
        if (data?.authenticated) {
          setAuthenticated(true);
          setCsrf(data.csrfToken || "");
        }
      })
      .catch(() => {
        if (active) setError("Không thể kiểm tra phiên quản trị.");
      })
      .finally(() => {
        if (active) setChecking(false);
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!authenticated) return undefined;
    let active = true;
    setLoading(true);
    Promise.all([
      adminRequest("GET", "/api/admin/summary", undefined, csrf),
      adminRequest("GET", "/api/admin/lockers", undefined, csrf),
    ])
      .then(([nextSummary, nextLockers]) => {
        if (!active) return;
        setSummary(nextSummary);
        setLockers(nextLockers);
        setSavedLockers(nextLockers);
        setLastUpdated(new Date());
      })
      .catch((e) => {
        if (active) setError(e.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [authenticated, csrf, reload]);

  useEffect(() => {
    if (!authenticated || section !== "rentals") return undefined;
    let active = true;
    setListLoading(true);
    const params = new URLSearchParams({
      page: String(rentalPage),
      size: String(pageSize),
    });
    Object.entries(appliedRentalFilters).forEach(([key, value]) => {
      if (value) params.set(key, value);
    });
    adminRequest("GET", `/api/admin/rentals?${params}`, undefined, csrf)
      .then((data) => {
        if (active) setRentals(data);
      })
      .catch((e) => {
        if (active) setError(e.message);
      })
      .finally(() => {
        if (active) setListLoading(false);
      });
    return () => {
      active = false;
    };
  }, [authenticated, section, csrf, rentalPage, appliedRentalFilters, reload]);

  useEffect(() => {
    if (!authenticated || section !== "cards") return undefined;
    let active = true;
    setListLoading(true);
    const params = new URLSearchParams({
      page: String(cardPage),
      size: String(pageSize),
    });
    if (appliedCardQuery) params.set("query", appliedCardQuery);
    adminRequest("GET", `/api/admin/cards?${params}`, undefined, csrf)
      .then((data) => {
        if (active) setCards(data);
      })
      .catch((e) => {
        if (active) setError(e.message);
      })
      .finally(() => {
        if (active) setListLoading(false);
      });
    return () => {
      active = false;
    };
  }, [authenticated, section, csrf, cardPage, appliedCardQuery, reload]);

  useEffect(() => {
    if (!authenticated || section !== "cards" || !selectedCard)
      return undefined;
    let active = true;
    setDetailLoading(true);
    setCardDetail(null);
    adminRequest(
      "GET",
      `/api/admin/cards/${encodeURIComponent(selectedCard)}?page=${detailPage}&size=10`,
      undefined,
      csrf,
    )
      .then((data) => {
        if (active) setCardDetail(data);
      })
      .catch((e) => {
        if (active) setError(e.message);
      })
      .finally(() => {
        if (active) setDetailLoading(false);
      });
    return () => {
      active = false;
    };
  }, [authenticated, section, csrf, selectedCard, detailPage, reload]);

  async function login(event) {
    event.preventDefault();
    if (busy || loginRetryAt > Date.now()) return;
    setBusy(true);
    setError("");
    try {
      const data = await adminRequest("POST", "/api/admin/auth/login", {
        password,
      });
      setCsrf(data.csrfToken);
      setPassword("");
      setNotice("");
      setAuthenticated(true);
    } catch (e) {
      if (e.retryAfterSeconds) {
        setLoginRetrySeconds(e.retryAfterSeconds);
        setLoginRetryAt(Date.now() + e.retryAfterSeconds * 1000);
      }
      setPassword("");
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  async function logout() {
    if (
      dirty &&
      !window.confirm("Bạn có cấu hình chưa lưu. Bỏ thay đổi và đăng xuất?")
    )
      return;
    setBusy(true);
    try {
      await adminRequest("POST", "/api/admin/auth/logout", {}, csrf);
      setAuthenticated(false);
      setCsrf("");
      setSelectedCard("");
      setCardDetail(null);
      setSummary(null);
      setLockers([]);
      setSavedLockers([]);
      setRentals(null);
      setCards(null);
      setSyncPin("");
      setNotice("");
      setError("");
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  async function saveLocker(locker) {
    const rate = Number(locker.rate);
    if (!Number.isInteger(rate) || rate < 1 || rate > 1000000000) {
      setError("Giá thuê phải là số nguyên từ 1 đến 1.000.000.000 đồng.");
      return;
    }
    setBusy(true);
    setSavingLocker(locker.id);
    setError("");
    setNotice("");
    try {
      await adminRequest(
        "PUT",
        `/api/admin/lockers/${locker.id}`,
        {
          size: locker.size,
          rate: Number(locker.rate),
        },
        csrf,
      );
      setNotice(`Đã lưu cấu hình tủ ${locker.id}.`);
      setSavedLockers((items) =>
        items.map((item) =>
          item.id === locker.id ? { ...locker, rate } : item,
        ),
      );
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
      setSavingLocker(null);
    }
  }

  async function syncCard() {
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const result = await adminRequest(
        "POST",
        "/api/admin/cards/sync-connected",
        { pin: syncPin },
        csrf,
      );
      setSyncPin("");
      setNotice(`Đã đồng bộ thẻ ${result.cardId || "đang kết nối"} từ applet.`);
      setReload((value) => value + 1);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  function updateLocker(id, field, value) {
    setLockers((items) =>
      items.map((item) =>
        item.id === id ? { ...item, [field]: value } : item,
      ),
    );
  }

  if (checking)
    return (
      <div className="admin-shell admin-auth-shell">
        <div className="admin-session-check" role="status">
          <span className="admin-spinner" />
          Đang kiểm tra phiên quản trị…
        </div>
      </div>
    );

  const feedback = (
    <Toast
      message={error || notice}
      error={Boolean(error)}
      onClose={() => {
        setError("");
        setNotice("");
      }}
    />
  );

  if (!authenticated)
    return (
      <div className="admin-shell admin-auth-shell">
        <div className="admin-auth-story">
          <a className="admin-auth-brand" href="/">
            <span className="admin-brand-mark">
              <Icon name="locker" size={26} />
            </span>
            Smart Locker<span>ADMIN</span>
          </a>
          <div className="admin-auth-copy">
            <span className="admin-eyebrow">
              SMART LOCKER / MANAGEMENT CONSOLE
            </span>
            <h1>
              Vận hành thông minh.
              <br />
              Quản lý chủ động.
            </h1>
            <p>
              Một không gian tập trung cho hệ thống tủ, giao dịch và thẻ thông
              minh của bạn.
            </p>
            <div className="admin-auth-illustration" aria-hidden="true">
              {Array.from({ length: 6 }, (_, i) => (
                <div key={i}>
                  <span>{String(i + 1).padStart(2, "0")}</span>
                  <i />
                </div>
              ))}
            </div>
          </div>
          <small>Smart Locker · Hệ thống quản lý tủ thông minh</small>
        </div>
        <div className="admin-auth-form-wrap">
          <form className="admin-login" onSubmit={login}>
            <span className="admin-login-icon">
              <Icon name="shield" size={28} />
            </span>
            <span className="admin-eyebrow">CỔNG QUẢN TRỊ</span>
            <h2>Chào mừng trở lại</h2>
            <p>Đăng nhập để truy cập không gian quản lý.</p>
            {feedback}
            <label htmlFor="admin-password">Mật khẩu quản trị</label>
            <input
              id="admin-password"
              type="password"
              autoComplete="current-password"
              placeholder="Nhập mật khẩu của bạn"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
              autoFocus
              maxLength={128}
              disabled={busy || loginRetrySeconds > 0}
            />
            <button
              className="btn w"
              disabled={busy || loginRetrySeconds > 0}
              type="submit"
            >
              {busy
                ? "Đang xác minh…"
                : loginRetrySeconds > 0
                  ? `Thử lại sau ${Math.floor(loginRetrySeconds / 60)}:${String(loginRetrySeconds % 60).padStart(2, "0")}`
                  : "Đăng nhập"}
              <Icon name="arrow" size={18} />
            </button>
            <div className="admin-login-foot">
              <Icon name="shield" size={15} />
              Chỉ dành cho quản trị viên được cấp quyền.
            </div>
            <a className="admin-back" href="/">
              ← Quay lại hệ thống tủ
            </a>
          </form>
        </div>
      </div>
    );

  return (
    <div className="admin-shell admin-dashboard">
      <a className="admin-skip" href="#admin-main">
        Đến nội dung chính
      </a>
      <aside className="admin-sidebar">
        <a className="admin-brand" href="/admin">
          <span className="admin-brand-mark">
            <Icon name="locker" size={25} />
          </span>
          <span>
            Smart Locker<small>MANAGEMENT CONSOLE</small>
          </span>
        </a>
        <div className="admin-workspace">
          <span className="admin-workspace-avatar">SL</span>
          <div>
            <b>Không gian quản trị</b>
            <small>Hệ thống tủ thông minh</small>
          </div>
        </div>
        <span className="admin-nav-label">QUẢN LÝ HỆ THỐNG</span>
        <nav className="admin-nav" aria-label="Khu vực quản trị">
          {sections.map(([id, label, icon]) => (
            <button
              key={id}
              className={section === id ? "selected" : ""}
              aria-current={section === id ? "page" : undefined}
              onClick={() => navigate(id)}
            >
              <Icon name={icon} />
              <span>{label}</span>
              {id === "rentals" && Number(summary?.pendingRentals) > 0 && (
                <em>{summary.pendingRentals}</em>
              )}
            </button>
          ))}
        </nav>
        <div className="admin-sidebar-bottom">
          <div className="admin-sidebar-note">
            <Icon name="shield" />
            <b>Quản trị tập trung</b>
            <p>Cấu hình và theo dõi hệ thống trong cùng một không gian.</p>
          </div>
          <a href="/">
            <Icon name="arrow" size={17} />
            Mở hệ thống tủ
          </a>
          <button onClick={logout} disabled={busy}>
            <Icon name="logout" size={17} />
            Đăng xuất
          </button>
        </div>
      </aside>
      <div className="admin-main-wrap">
        <header className="admin-topbar">
          <div className="admin-breadcrumb">
            Không gian quản trị <span>/</span>
            <b>{currentSection[1]}</b>
          </div>
          <div className="admin-account">
            <span className="admin-account-avatar">
              <Icon name="user" size={18} />
            </span>
            <div>
              <b>Quản trị viên</b>
              <small>Quản lý hệ thống</small>
            </div>
          </div>
        </header>
        <main id="admin-main" className="admin-content">
          <div className="admin-page-heading">
            <div>
              <span className="admin-eyebrow">SMART LOCKER ADMIN</span>
              <h1>{currentSection[1]}</h1>
              <p>{currentSection[3]}</p>
            </div>
            <div className="admin-page-tools">
              <small>
                <Icon name="clock" size={14} />
                {lastUpdated
                  ? `Cập nhật ${lastUpdated.toLocaleTimeString("vi-VN", { hour: "2-digit", minute: "2-digit" })}`
                  : "Chưa có dữ liệu"}
              </small>
              <button
                className="btn ghost"
                disabled={loading || busy}
                onClick={() => {
                  if (
                    dirty &&
                    !window.confirm(
                      "Tải lại sẽ bỏ các thay đổi cấu hình chưa lưu. Tiếp tục?",
                    )
                  )
                    return;
                  setError("");
                  setNotice("");
                  setReload((value) => value + 1);
                }}
              >
                <Icon name="refresh" size={16} />
                {loading ? "Đang tải…" : "Làm mới"}
              </button>
            </div>
          </div>
          {feedback}
          {section !== "virtual-cards" && (
            <section
              className="admin-stats"
              aria-label="Thống kê hệ thống"
              aria-busy={loading}
            >
              {[
                [
                  "Tổng số tủ",
                  summary?.lockers,
                  "locker",
                  "Tủ trong hệ thống",
                  "blue",
                ],
                [
                  "Đang cho thuê",
                  summary?.activeRentals,
                  "history",
                  "Lượt thuê đang hoạt động",
                  "teal",
                ],
                [
                  "Chờ xử lý",
                  summary?.pendingRentals,
                  "clock",
                  "Chờ thanh toán / lấy đồ",
                  "amber",
                ],
                [
                  "Thẻ đã lưu",
                  summary?.cards,
                  "card",
                  "Hồ sơ thẻ trong kho lưu trữ",
                  "violet",
                ],
              ].map(([label, value, icon, hint, color]) => (
                <div className="admin-stat" key={label}>
                  <div>
                    <span>{label}</span>
                    <span className={`admin-stat-icon ${color}`}>
                      <Icon name={icon} size={20} />
                    </span>
                  </div>
                  <strong>{value ?? "—"}</strong>
                  <small>{hint}</small>
                </div>
              ))}
            </section>
          )}
          {loading && !summary ? (
            <div className="admin-box admin-empty" role="status">
              <span className="admin-spinner" />
              Đang tải dữ liệu hệ thống…
            </div>
          ) : (
            <>
              {section === "overview" && (
                <AdminOverview
                  summary={summary}
                  lockers={lockers}
                  onNavigate={navigate}
                />
              )}
              {section === "operations" && (
                <AdminSystemPanel
                  csrf={csrf}
                  refreshKey={reload}
                  onNotice={(msg) => {
                    setError("");
                    setNotice(msg);
                  }}
                  onError={(msg) => {
                    setNotice("");
                    setError(msg);
                  }}
                />
              )}
              {section === "topups" && (
                <AdminTopups
                  csrf={csrf}
                  refreshKey={reload}
                  onError={(msg) => {
                    setNotice("");
                    setError(msg);
                  }}
                />
              )}
              {section === "users" && (
                <AdminProfilesPanel
                  csrf={csrf}
                  refreshKey={reload}
                  onNotice={(msg) => {
                    setError("");
                    setNotice(msg);
                  }}
                  onError={(msg) => {
                    setNotice("");
                    setError(msg);
                  }}
                  onIssue={(code) => {
                    setIssueProfile(code);
                    navigate("virtual-cards");
                  }}
                />
              )}
              {section === "virtual-cards" && (
                <AdminCardsPanel
                  csrf={csrf}
                  refreshKey={reload}
                  initialProfile={issueProfile}
                  onNotice={(msg) => {
                    setError("");
                    setNotice(msg);
                  }}
                  onError={(msg) => {
                    setNotice("");
                    setError(msg);
                  }}
                />
              )}

              {section === "lockers" && (
                <section className="admin-box">
                  <div className="admin-section-heading">
                    <div>
                      <h2>Cấu hình tủ</h2>
                      <small>
                        Thay đổi cỡ tủ và giá áp dụng cho lượt thuê mới.
                      </small>
                    </div>
                    <span className="admin-count">
                      {lockers.length} ngăn tủ
                    </span>
                  </div>
                  <div className="admin-table-wrap" aria-busy={listLoading}>
                    <table>
                      <thead>
                        <tr>
                          <th>Tủ</th>
                          <th>Cỡ</th>
                          <th>Giá/giờ (VNĐ)</th>
                          <th>Thao tác</th>
                        </tr>
                      </thead>
                      <tbody>
                        {!lockers.length && (
                          <tr>
                            <td colSpan="4" className="admin-empty">
                              Chưa có cấu hình tủ.
                            </td>
                          </tr>
                        )}
                        {lockers.map((locker) => (
                          <tr key={locker.id}>
                            <td>
                              <span className="admin-locker-id">
                                <Icon name="locker" size={18} />
                                <b>Tủ {String(locker.id).padStart(2, "0")}</b>
                              </span>
                            </td>
                            <td>
                              <select
                                aria-label={`Kích cỡ tủ ${locker.id}`}
                                disabled={busy}
                                value={locker.size}
                                onChange={(event) =>
                                  updateLocker(
                                    locker.id,
                                    "size",
                                    event.target.value,
                                  )
                                }
                              >
                                <option value="S">Nhỏ (S)</option>
                                <option value="M">Vừa (M)</option>
                                <option value="L">Lớn (L)</option>
                              </select>
                            </td>
                            <td>
                              <input
                                type="number"
                                aria-label={`Giá thuê tủ ${locker.id}`}
                                disabled={busy}
                                step="1"
                                min="1"
                                max="1000000000"
                                value={locker.rate}
                                onChange={(event) =>
                                  updateLocker(
                                    locker.id,
                                    "rate",
                                    event.target.value,
                                  )
                                }
                              />
                            </td>
                            <td>
                              <button
                                className="btn sm"
                                disabled={
                                  busy ||
                                  !savedLockers.some(
                                    (saved) =>
                                      saved.id === locker.id &&
                                      (saved.size !== locker.size ||
                                        Number(saved.rate) !==
                                          Number(locker.rate)),
                                  )
                                }
                                onClick={() => saveLocker(locker)}
                              >
                                {savingLocker === locker.id
                                  ? "Đang lưu…"
                                  : "Lưu thay đổi"}
                              </button>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </section>
              )}

              {section === "rentals" && (
                <section className="admin-box">
                  <div className="admin-section-heading">
                    <div>
                      <h2>Lịch sử thuê tủ</h2>
                      <small>
                        Tra cứu các lượt thuê đã lưu trong cơ sở dữ liệu.
                      </small>
                    </div>
                  </div>
                  <form
                    className="admin-filters"
                    onSubmit={(event) => {
                      event.preventDefault();
                      setRentalPage(0);
                      setAppliedRentalFilters({ ...rentalFilters });
                    }}
                  >
                    <select
                      aria-label="Lọc theo trạng thái thuê"
                      value={rentalFilters.status}
                      onChange={(event) =>
                        setRentalFilters((value) => ({
                          ...value,
                          status: event.target.value,
                        }))
                      }
                    >
                      <option value="">Tất cả trạng thái</option>
                      <option value="ACTIVE">Đang thuê</option>
                      <option value="COMPLETED">Đã hoàn tất</option>
                      <option value="PAYMENT_PENDING">Chờ thanh toán</option>
                      <option value="RETRIEVAL_PENDING">Chờ lấy đồ</option>
                      <option value="CANCELLED">Đã hủy</option>
                    </select>
                    <input
                      type="text"
                      aria-label="Lọc theo mã thẻ"
                      placeholder="Mã thẻ"
                      value={rentalFilters.cardId}
                      onChange={(event) =>
                        setRentalFilters((value) => ({
                          ...value,
                          cardId: event.target.value,
                        }))
                      }
                    />
                    <input
                      type="number"
                      min="1"
                      aria-label="Lọc theo số tủ"
                      placeholder="Số tủ"
                      value={rentalFilters.lockerId}
                      onChange={(event) =>
                        setRentalFilters((value) => ({
                          ...value,
                          lockerId: event.target.value,
                        }))
                      }
                    />
                    <button
                      className="btn sm"
                      type="submit"
                      disabled={listLoading}
                    >
                      Áp dụng
                    </button>
                    <button
                      className="btn sm ghost"
                      type="button"
                      disabled={listLoading}
                      onClick={() => {
                        const empty = { status: "", cardId: "", lockerId: "" };
                        setRentalFilters(empty);
                        setAppliedRentalFilters(empty);
                        setRentalPage(0);
                      }}
                    >
                      Xóa bộ lọc
                    </button>
                  </form>
                  <div className="admin-table-wrap" aria-busy={listLoading}>
                    <table>
                      <thead>
                        <tr>
                          <th>Mã</th>
                          <th>Tủ</th>
                          <th>Thẻ</th>
                          <th>Trạng thái</th>
                          <th>Bắt đầu</th>
                          <th>Kết thúc</th>
                          <th>Phí</th>
                        </tr>
                      </thead>
                      <tbody>
                        {listLoading && (
                          <tr>
                            <td
                              colSpan="7"
                              className="admin-empty"
                              role="status"
                            >
                              Đang tải lịch sử thuê…
                            </td>
                          </tr>
                        )}
                        {!listLoading &&
                          rentals?.content?.map((rental) => (
                            <tr key={rental.id}>
                              <td>{rental.id}</td>
                              <td>{rental.lockerId}</td>
                              <td className="break-all">{rental.cardId}</td>
                              <td>
                                <StatusTag value={rental.status} />
                              </td>
                              <td>{dateTime(rental.startAt)}</td>
                              <td>{dateTime(rental.endAt)}</td>
                              <td>{vnd(rental.total)}</td>
                            </tr>
                          ))}
                        {!listLoading && rentals?.content?.length === 0 && (
                          <tr>
                            <td colSpan="7">Không có dữ liệu.</td>
                          </tr>
                        )}
                      </tbody>
                    </table>
                  </div>
                  <Pager
                    result={rentals}
                    loading={listLoading}
                    onPage={setRentalPage}
                  />
                </section>
              )}

              {section === "cards" && (
                <>
                  <section className="admin-box">
                    <div className="admin-section-heading">
                      <div>
                        <h2>Lưu trữ thẻ</h2>
                        <small>
                          Bản sao hồ sơ và số dư được cập nhật khi thẻ được đọc
                          hoặc giao dịch.
                        </small>
                      </div>
                      <div className="admin-sync">
                        <input
                          type="password"
                          inputMode="numeric"
                          autoComplete="off"
                          aria-label="PIN của thẻ đang kết nối"
                          placeholder="PIN thẻ"
                          value={syncPin}
                          onChange={(event) => setSyncPin(event.target.value)}
                        />
                        <button
                          className="btn sm"
                          disabled={busy || !syncPin}
                          onClick={syncCard}
                        >
                          Đồng bộ thẻ
                        </button>
                      </div>
                    </div>
                    <form
                      className="admin-filters"
                      onSubmit={(event) => {
                        event.preventDefault();
                        setCardPage(0);
                        setAppliedCardQuery(cardQuery.trim());
                        setSelectedCard("");
                        setCardDetail(null);
                      }}
                    >
                      <input
                        type="text"
                        aria-label="Tìm thẻ theo mã thẻ hoặc mã người dùng"
                        placeholder="Tìm mã thẻ hoặc mã người dùng"
                        value={cardQuery}
                        onChange={(event) => setCardQuery(event.target.value)}
                      />
                      <button
                        className="btn sm"
                        type="submit"
                        disabled={listLoading}
                      >
                        Tìm kiếm
                      </button>
                    </form>
                    <div className="admin-table-wrap">
                      <table>
                        <thead>
                          <tr>
                            <th>Mã thẻ</th>
                            <th>Chủ thẻ</th>
                            <th>Số dư lưu</th>
                            <th>PIN trên thẻ</th>
                            <th>Revision</th>
                            <th>Lần cuối thấy</th>
                            <th>Đồng bộ</th>
                          </tr>
                        </thead>
                        <tbody>
                          {listLoading && (
                            <tr>
                              <td
                                colSpan="7"
                                className="admin-empty"
                                role="status"
                              >
                                Đang tải dữ liệu thẻ…
                              </td>
                            </tr>
                          )}
                          {!listLoading &&
                            cards?.content?.map((item) => (
                              <tr
                                key={item.cardId}
                                className={
                                  selectedCard === item.cardId
                                    ? "selected-row"
                                    : ""
                                }
                              >
                                <td className="break-all">
                                  <button
                                    className="admin-card-link"
                                    onClick={() => {
                                      setCardDetail(null);
                                      setSelectedCard(item.cardId);
                                      setDetailPage(0);
                                    }}
                                  >
                                    {item.cardId}
                                  </button>
                                </td>
                                <td>{item.hoten || item.maND || "—"}</td>
                                <td>{vnd(item.balance)}</td>
                                <td>
                                  <CardPinStatus card={item} />
                                </td>
                                <td>{item.cardRevision ?? "—"}</td>
                                <td>{dateTime(item.lastSeenAt)}</td>
                                <td>{dateTime(item.lastSyncedAt)}</td>
                              </tr>
                            ))}
                          {!listLoading && cards?.content?.length === 0 && (
                            <tr>
                              <td colSpan="7">Chưa có thẻ phù hợp.</td>
                            </tr>
                          )}
                        </tbody>
                      </table>
                    </div>
                    <Pager
                      result={cards}
                      loading={listLoading}
                      onPage={setCardPage}
                    />
                  </section>

                  {selectedCard && detailLoading && (
                    <div className="admin-box admin-empty" role="status">
                      Đang tải hồ sơ thẻ…
                    </div>
                  )}
                  {cardDetail && (
                    <section className="admin-box">
                      <div className="admin-section-heading">
                        <div>
                          <h2>Thẻ {cardDetail.card.cardId}</h2>
                          <small>
                            Ảnh chụp hồ sơ và nhật ký giao dịch trên thẻ.
                          </small>
                        </div>
                        <button
                          className="btn sm ghost"
                          onClick={() => {
                            setSelectedCard("");
                            setCardDetail(null);
                          }}
                        >
                          Đóng
                        </button>
                      </div>
                      <CardPinStatus card={cardDetail.card} />
                      <div className="admin-card-profile">
                        {cardDetail.card.anh && (
                          <img
                            src={`data:image/jpeg;base64,${cardDetail.card.anh}`}
                            alt="Ảnh hồ sơ thẻ"
                          />
                        )}
                        <div className="admin-profile-grid">
                          <span>
                            Mã người dùng <b>{cardDetail.card.maND || "—"}</b>
                          </span>
                          <span>
                            Họ tên <b>{cardDetail.card.hoten || "—"}</b>
                          </span>
                          <span>
                            Ngày sinh <b>{cardDetail.card.ngaysinh || "—"}</b>
                          </span>
                          <span>
                            Quê quán <b>{cardDetail.card.quequan || "—"}</b>
                          </span>
                          <span>
                            Số dư gần nhất <b>{vnd(cardDetail.card.balance)}</b>
                          </span>
                          <span>
                            Revision applet{" "}
                            <b>{cardDetail.card.cardRevision ?? "—"}</b>
                          </span>
                          <span>
                            Đồng bộ lần cuối{" "}
                            <b>{dateTime(cardDetail.card.lastSyncedAt)}</b>
                          </span>
                        </div>
                      </div>
                      <h3 className="admin-subheading">
                        Lịch sử giao dịch thẻ
                      </h3>
                      <div className="admin-table-wrap">
                        <table>
                          <thead>
                            <tr>
                              <th>Thời gian</th>
                              <th>Loại</th>
                              <th>Trạng thái</th>
                              <th>Số tiền</th>
                              <th>Số dư trước → sau</th>
                              <th>Revision</th>
                            </tr>
                          </thead>
                          <tbody>
                            {(cardDetail.operations?.content || []).map(
                              (op) => (
                                <tr key={op.id}>
                                  <td>{dateTime(op.createdAt)}</td>
                                  <td>{op.type}</td>
                                  <td>
                                    <StatusTag value={op.status} />
                                  </td>
                                  <td>{vnd(op.amount)}</td>
                                  <td>
                                    {vnd(op.beforeBalance)} →{" "}
                                    {vnd(op.afterBalance)}
                                  </td>
                                  <td>
                                    {op.beforeRevision ?? "—"} →{" "}
                                    {op.afterRevision ?? "—"}
                                  </td>
                                </tr>
                              ),
                            )}
                            {cardDetail.operations?.content?.length === 0 && (
                              <tr>
                                <td colSpan="6">Chưa có giao dịch.</td>
                              </tr>
                            )}
                          </tbody>
                        </table>
                      </div>
                      <Pager
                        result={cardDetail.operations}
                        onPage={(page) => setDetailPage(page)}
                      />
                      <h3 className="admin-subheading">Ảnh chụp dữ liệu thẻ</h3>
                      <div className="admin-table-wrap">
                        <table>
                          <thead>
                            <tr>
                              <th>Thời gian</th>
                              <th>Họ tên</th>
                              <th>Mã người dùng</th>
                              <th>Số dư</th>
                              <th>Revision</th>
                            </tr>
                          </thead>
                          <tbody>
                            {(cardDetail.snapshots?.content || []).map(
                              (snapshot) => (
                                <tr key={snapshot.id}>
                                  <td>{dateTime(snapshot.capturedAt)}</td>
                                  <td>{snapshot.hoten || "—"}</td>
                                  <td>{snapshot.maND || "—"}</td>
                                  <td>{vnd(snapshot.balance)}</td>
                                  <td>{snapshot.cardRevision ?? "—"}</td>
                                </tr>
                              ),
                            )}
                            {cardDetail.snapshots?.content?.length === 0 && (
                              <tr>
                                <td colSpan="5">Chưa có ảnh chụp.</td>
                              </tr>
                            )}
                          </tbody>
                        </table>
                      </div>
                    </section>
                  )}
                </>
              )}
            </>
          )}
          <footer className="admin-footer">
            <span>Smart Locker · Management Console</span>
            <span>Không gian vận hành hệ thống</span>
          </footer>
        </main>
      </div>
    </div>
  );
}
