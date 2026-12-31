import { useCallback, useEffect, useState } from "react";
import { adminRequest } from "../../../core/api/adminApi";
import CardPinStatus from "./CardPinStatus";
import AdminCardDetails from "./AdminCardDetails";

const labels = {
  PERSONALIZING: "Đang cấp phát / cần tiếp tục",
  PRE_PERSONALIZED: "Thẻ cũ chưa ghi applet",
  ISSUED_INACTIVE: "Cần đổi PIN mặc định",
  ACTIVE: "Đã kích hoạt",
  LOCKED: "Đã khóa quản trị",
  REVOKED: "Đã thu hồi",
};
export default function AdminCardsPanel({
  csrf,
  refreshKey,
  initialProfile = "",
  onNotice,
  onError,
}) {
  const [cards, setCards] = useState([]),
    [profiles, setProfiles] = useState([]);
  const [profileCode, setProfileCode] = useState(initialProfile),
    [search, setSearch] = useState("");
  const [loading, setLoading] = useState(true),
    [busy, setBusy] = useState(false);
  const [activation, setActivation] = useState(null);
  const [selectedCard, setSelectedCard] = useState(null),
    [statusFilter, setStatusFilter] = useState("");
  const [pinFilter, setPinFilter] = useState("");
  const [showDeleted, setShowDeleted] = useState(false),
    [diagnostic, setDiagnostic] = useState(null);
  const [readers, setReaders] = useState([]),
    [reader, setReader] = useState("");
  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [cardData, userData] = await Promise.all([
        adminRequest(
          "GET",
          `/api/admin/virtual-cards?includeDeleted=${showDeleted}`,
          undefined,
          csrf,
        ),
        adminRequest("GET", "/api/admin/profiles", undefined, csrf),
      ]);
      setCards(cardData.cards);
      setProfiles(userData.profiles.filter((p) => p.username));
      setSelectedCard((current) =>
        current
          ? cardData.cards.find((c) => c.cardId === current.cardId) || null
          : null,
      );
    } catch (e) {
      onError(e.message);
    } finally {
      setLoading(false);
    }
  }, [csrf, showDeleted]);
  useEffect(() => {
    load();
  }, [load, refreshKey]);
  useEffect(() => {
    setProfileCode(initialProfile);
  }, [initialProfile]);
  useEffect(() => {
    let active = true;
    adminRequest("GET", "/api/readers", undefined, csrf)
      .then((data) => {
        if (active) setReaders(data.readers || []);
      })
      .catch((e) => {
        if (active) onError(e.message);
      });
    return () => {
      active = false;
    };
  }, [csrf]);
  async function diagnose() {
    if (busy) return;
    setBusy(true);
    setDiagnostic(null);
    try {
      const data = await adminRequest(
        "POST",
        "/api/admin/cards/diagnose-reader",
        { reader },
        csrf,
      );
      setDiagnostic(data);
      await load();
    } catch (e) {
      onError(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function copy(value, label) {
    try {
      await navigator.clipboard.writeText(value);
      onNotice(`Đã sao chép ${label}.`);
    } catch {
      onError("Không sao chép được. Vui lòng chọn mã và sao chép thủ công.");
    }
  }
  const current = cards.find(
    (c) => c.profileCode === profileCode && c.lifecycleStatus !== "REVOKED",
  );
  async function issue(e) {
    e.preventDefault();
    if (busy || !profileCode) return;
    setBusy(true);
    setActivation(null);
    try {
      const data = await adminRequest(
        "POST",
        `/api/admin/profiles/${profileCode}/issue-card`,
        { reader },
        csrf,
      );
      setActivation(data.card);
      onNotice(
        `Đã cấp thẻ ${data.card.cardId} xuống applet. Người dùng kết nối lại thẻ và dùng PIN mặc định để đặt PIN.`,
      );
      await load();
    } catch (e) {
      onError(e.message);
      await load();
    } finally {
      setBusy(false);
    }
  }
  async function action(card, action) {
    if (busy) return;
    const actionLabels = {
      revoke: "thu hồi thẻ trên applet",
      lock: "khóa thẻ",
      unlock: "mở khóa thẻ",
      restore: "khôi phục thẻ đã thu hồi",
      "reset-pin":
        "đặt lại PIN trên applet (giữ số dư và hồ sơ, tạo PIN mặc định mới)",
      delete: "xóa thẻ khỏi danh sách (giữ lịch sử giao dịch)",
      unarchive: "hiện lại thẻ đã xóa",
      "report-unusable":
        "báo mất/hỏng và ngừng chấp nhận thẻ tại server (không ghi lên chip, không tự chuyển số dư)",
    };
    if (
      action !== "verify-integrity" &&
      !window.confirm(
        `Xác nhận ${actionLabels[action]} cho thẻ ${card.cardId}?`,
      )
    )
      return;
    setBusy(true);
    try {
      const data = await adminRequest(
        "POST",
        `/api/admin/virtual-cards/${encodeURIComponent(card.cardId)}/action`,
        { action },
        csrf,
      );
      if (action === "verify-integrity") {
        if (data.result.integrityValid)
          onNotice("Bản lưu hồ sơ cấp phát khớp chữ ký.");
        else
          onError(
            "Bản lưu hồ sơ cấp phát không khớp chữ ký hoặc là dữ liệu cũ chưa có chữ ký mới.",
          );
      } else {
        if (action === "reset-pin") setActivation(data.result);
        onNotice(`Đã ${actionLabels[action]}.`);
      }
      await load();
    } catch (e) {
      onError(e.message);
    } finally {
      setBusy(false);
    }
  }
  const filtered = cards.filter(
    (c) =>
      (!statusFilter || c.lifecycleStatus === statusFilter) &&
      (!pinFilter || c.pinStatus === pinFilter) &&
      [c.cardId, c.hoTen, c.assignedUsername, c.profileCode].some((value) =>
        value?.toLowerCase().includes(search.toLowerCase()),
      ),
  );
  return (
    <div className="admin-virtual">
      <section className="admin-box">
        <div className="admin-section-heading">
          <div>
            <h2>Cấp thẻ cho hồ sơ</h2>
            <small>
              Đặt thẻ trắng có applet mới vào đầu đọc PC/SC. Hồ sơ phải có tài
              khoản trước khi cấp thẻ.
            </small>
          </div>
        </div>
        <div className="admin-filters">
          <select
            aria-label="Đầu đọc cấp phát và chẩn đoán"
            value={reader}
            disabled={busy}
            onChange={(e) => setReader(e.target.value)}
          >
            <option value="">Tự chọn đầu đọc có thẻ</option>
            {readers.map((item) => (
              <option key={item.name} value={item.name}>
                {item.name}
                {item.cardPresent ? " · có thẻ" : " · chưa có thẻ"}
              </option>
            ))}
          </select>
          <button className="btn ghost" disabled={busy} onClick={diagnose}>
            Chẩn đoán thẻ trong đầu đọc
          </button>
        </div>
        {diagnostic && (
          <div
            className={`admin-message ${diagnostic.protocolVersion < 5 || diagnostic.registryStatus === "REVOKED" || diagnostic.appletState === 0 || (diagnostic.pin?.created && diagnostic.pin?.tries === 0) ? "error" : "success"}`}
            role="status"
          >
            <span>
              <b>Thẻ {diagnostic.cardId}</b> · {diagnostic.reader}
              <br />
              Phiên bản applet:{" "}
              {diagnostic.protocolVersion || "Cũ, chưa hỗ trợ giao thức mới"} ·
              Trạng thái trên thẻ:{" "}
              {{
                0: "Chưa cấp phát hoàn tất",
                1: "Cần đổi PIN mặc định",
                2: "Hoạt động",
                3: "Đã khóa",
                4: "Đã thu hồi",
              }[diagnostic.appletState] || "Không xác định"}
              <br />
              PIN trên thẻ:{" "}
              {diagnostic.pin?.created
                ? diagnostic.pin.tries === 0
                  ? "Bị khóa do hết lượt nhập PIN"
                  : `Chưa bị khóa · còn ${diagnostic.pin.tries}/3 lần thử`
                : "Chưa có PIN"}
              .<br />
              Trạng thái database:{" "}
              {labels[diagnostic.registryStatus] || "Chưa đăng ký"}.{" "}
              {diagnostic.protocolVersion < 5
                ? "Cần nạp CAP giao thức 5 (AES/RSA/ảnh) trong JCIDE; chỉ sửa file nguồn chưa cập nhật applet đang chạy."
                : diagnostic.registryStatus === "REVOKED"
                  ? "Thẻ này đã thu hồi, quét sẽ bị chặn. Khôi phục đúng thẻ hoặc cấp thẻ mới cho hồ sơ."
                  : diagnostic.appletState === 0
                    ? "Chọn Tiếp tục cấp thẻ để hoàn tất ghi xuống applet."
                    : ""}
            </span>
          </div>
        )}
        <form className="admin-filters" onSubmit={issue}>
          <select
            aria-label="Hồ sơ nhận thẻ"
            value={profileCode}
            required
            disabled={busy || loading}
            onChange={(e) => setProfileCode(e.target.value)}
          >
            <option value="">Chọn hồ sơ người dùng</option>
            {profiles.map((p) => (
              <option value={p.code} key={p.code}>
                {p.fullName} — {p.username} — {p.code}
              </option>
            ))}
          </select>
          <button
            className="btn"
            disabled={
              busy ||
              loading ||
              !profileCode ||
              Boolean(current && current.lifecycleStatus !== "PERSONALIZING")
            }
          >
            {busy
              ? "Đang ghi applet…"
              : current?.lifecycleStatus === "PERSONALIZING"
                ? "Tiếp tục cấp thẻ"
                : "Cấp thẻ xuống applet"}
          </button>
        </form>
        {current && (
          <p>
            <small>
              Thẻ hiện tại: <b>{current.cardId}</b> ·{" "}
              {labels[current.lifecycleStatus] || current.lifecycleStatus}
            </small>
          </p>
        )}
        <div className="admin-attention">
          <div>
            <b>Smart card là nguồn dữ liệu chính</b>
            <p>
              Mã thẻ, hồ sơ định danh, PIN và số dư được ghi / kiểm tra trên
              applet. Nếu mất kết nối khi cấp, giữ nguyên thẻ và chọn “Tiếp tục
              cấp thẻ”. Không gỡ thẻ trong khi đang ghi.
            </p>
          </div>
        </div>
        {activation && (
          <div className="admin-message success" role="status">
            <span>
              Đã ghi thẻ <b>{activation.cardId}</b>. PIN mặc định:{" "}
              <b>{activation.defaultPin}</b>. Giao mã này trực tiếp cho chủ hồ
              sơ để đổi PIN mặc định trên thẻ.
            </span>
            <button
              type="button"
              onClick={() => setActivation(null)}
              aria-label="Ẩn PIN mặc định"
            >
              ×
            </button>
          </div>
        )}
      </section>
      <section className="admin-box">
        <div className="admin-section-heading">
          <div>
            <h2>Thẻ đã cấp và trạng thái xử lý</h2>
            <small>
              Trạng thái PIN là lần đọc gần nhất từ chip. Mở khóa quản trị không
              mở khóa PIN; dùng Đặt lại PIN khi hết lượt thử.
            </small>
          </div>
          <button
            className="btn sm ghost"
            disabled={busy || loading}
            onClick={load}
          >
            Làm mới
          </button>
        </div>
        <div className="admin-filters">
          <input
            aria-label="Tìm thẻ cấp phát"
            placeholder="Tìm mã thẻ, tên, hồ sơ hoặc tài khoản"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <select
            aria-label="Lọc trạng thái thẻ"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
          >
            <option value="">Tất cả trạng thái</option>
            {Object.entries(labels).map(([key, value]) => (
              <option key={key} value={key}>
                {value}
              </option>
            ))}
          </select>
          <select
            aria-label="Lọc trạng thái PIN"
            value={pinFilter}
            onChange={(e) => setPinFilter(e.target.value)}
          >
            <option value="">Tất cả trạng thái PIN</option>
            <option value="BLOCKED">Khóa do sai PIN</option>
            <option value="READY">PIN chưa bị khóa</option>
            <option value="CHANGE_REQUIRED">Cần đổi PIN mặc định</option>
            <option value="NOT_CREATED">Chưa có PIN</option>
            <option value="UNKNOWN">Chưa kiểm tra PIN</option>
          </select>
          <label
            style={{ display: "flex", gap: 8, alignItems: "center", margin: 0 }}
          >
            <input
              type="checkbox"
              checked={showDeleted}
              onChange={(e) => setShowDeleted(e.target.checked)}
            />
            Hiện thẻ đã xóa
          </label>
        </div>
        <div className="admin-table-wrap">
          <table>
            <thead>
              <tr>
                <th>Mã thẻ</th>
                <th>Hồ sơ</th>
                <th>Tài khoản</th>
                <th>Vòng đời</th>
                <th>PIN trên thẻ</th>
                <th>PIN mặc định</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan="7" className="admin-empty">
                    Đang tải thẻ…
                  </td>
                </tr>
              ) : filtered.length ? (
                filtered.map((card) => (
                  <tr key={card.cardId}>
                    <td>
                      <code>{card.cardId}</code>
                      {card.cryptoProtocol >= 4 && card.rsaFingerprint && (
                        <small
                          style={{ display: "block" }}
                          title={`SHA-256: ${card.rsaFingerprint}`}
                        >
                          RSA-2048 · AES
                        </small>
                      )}
                      <button
                        className="admin-card-link"
                        style={{ display: "block" }}
                        onClick={() => copy(card.cardId, "mã thẻ")}
                      >
                        Sao chép
                      </button>
                    </td>
                    <td>
                      {card.hoTen}
                      <small style={{ display: "block" }}>
                        {card.profileCode || "Chưa gắn hồ sơ"}
                      </small>
                    </td>
                    <td>{card.assignedUsername || "—"}</td>
                    <td>
                      <span
                        className={`tag ${card.lifecycleStatus === "ACTIVE" ? "green" : card.lifecycleStatus === "REVOKED" || card.lifecycleStatus === "LOCKED" ? "red" : "amber"}`}
                      >
                        {!card.profileCode
                          ? "Bản ghi cũ chưa cấp applet"
                          : labels[card.lifecycleStatus] ||
                            card.lifecycleStatus}
                      </span>
                    </td>
                    <td>
                      <CardPinStatus card={card} />
                    </td>
                    <td>
                      {card.defaultPin ? (
                        <details>
                          <summary>Xem mã</summary>
                          <code>{card.defaultPin}</code>
                          <button
                            className="admin-card-link"
                            onClick={() =>
                              copy(card.defaultPin, "PIN mặc định")
                            }
                          >
                            Sao chép mã
                          </button>
                        </details>
                      ) : (
                        "—"
                      )}
                    </td>
                    <td>
                      <div className="admin-virtual-actions">
                        <button
                          className="btn sm ghost"
                          onClick={() => setSelectedCard(card)}
                        >
                          Chi tiết
                        </button>
                        <button
                          className="btn sm ghost"
                          disabled={busy}
                          onClick={() => action(card, "verify-integrity")}
                        >
                          Kiểm tra hồ sơ
                        </button>
                        {card.deletedAt ? (
                          <button
                            className="btn sm ghost"
                            disabled={busy}
                            onClick={() => action(card, "unarchive")}
                          >
                            Hiện lại
                          </button>
                        ) : (
                          <>
                            {card.lifecycleStatus === "PERSONALIZING" && (
                              <button
                                className="btn sm"
                                disabled={busy}
                                onClick={() => setProfileCode(card.profileCode)}
                              >
                                Tiếp tục cấp
                              </button>
                            )}
                            {card.lifecycleStatus === "LOCKED" ? (
                              <button
                                className="btn sm ghost"
                                disabled={busy || !card.supportsManagement}
                                title={
                                  !card.supportsManagement
                                    ? "Thẻ cũ chưa có khóa quản trị trên applet"
                                    : "Mở khóa trên applet"
                                }
                                onClick={() => action(card, "unlock")}
                              >
                                Mở khóa
                              </button>
                            ) : (
                              ["ACTIVE", "ISSUED_INACTIVE"].includes(
                                card.lifecycleStatus,
                              ) && (
                                <button
                                  className="btn sm ghost"
                                  disabled={busy || !card.supportsManagement}
                                  onClick={() => action(card, "lock")}
                                >
                                  Khóa
                                </button>
                              )
                            )}
                            {card.lifecycleStatus !== "REVOKED" && (
                              <button
                                className="btn sm ghost"
                                disabled={
                                  busy ||
                                  !card.supportsManagement ||
                                  card.lifecycleStatus === "PERSONALIZING"
                                }
                                title={
                                  !card.supportsManagement
                                    ? "Thẻ cũ chưa có giao thức phục hồi PIN; cần cấp applet mới"
                                    : "Giữ nguyên số dư, tạo PIN mặc định mới trên thẻ"
                                }
                                onClick={() => action(card, "reset-pin")}
                              >
                                Đặt lại PIN
                              </button>
                            )}
                            {card.lifecycleStatus === "REVOKED" ? (
                              <>
                                <button
                                  className="btn sm ghost"
                                  disabled={busy || !card.supportsManagement}
                                  title={
                                    !card.supportsManagement
                                      ? "Thẻ cũ/chưa cấp hoàn tất: cấp lại applet mới cho hồ sơ"
                                      : "Khôi phục trên applet"
                                  }
                                  onClick={() => action(card, "restore")}
                                >
                                  Khôi phục
                                </button>
                                <button
                                  className="btn sm red"
                                  disabled={busy}
                                  onClick={() => action(card, "delete")}
                                >
                                  Xóa khỏi danh sách
                                </button>
                              </>
                            ) : (
                              <>
                                <button
                                  className="btn sm red"
                                  disabled={busy}
                                  onClick={() => action(card, "revoke")}
                                >
                                  Thu hồi
                                </button>
                                <button
                                  className="btn sm ghost"
                                  disabled={busy}
                                  onClick={() =>
                                    action(card, "report-unusable")
                                  }
                                >
                                  Báo mất / hỏng
                                </button>
                              </>
                            )}
                          </>
                        )}
                      </div>
                      {!card.supportsManagement && (
                        <small>
                          Applet cũ/chưa cấp hoàn tất: chưa có khóa phục hồi
                          PIN.
                        </small>
                      )}
                      {card.reportedUnusableAt && (
                        <small>
                          Đã ngừng chấp nhận tại server. Chưa xác nhận thu hồi
                          trên chip; số dư cần đối soát riêng.
                        </small>
                      )}
                    </td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan="7" className="admin-empty">
                    Chưa có thẻ phù hợp.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>
      {selectedCard && (
        <AdminCardDetails
          key={selectedCard.cardId}
          card={selectedCard}
          csrf={csrf}
          onError={onError}
          onClose={() => setSelectedCard(null)}
        />
      )}
    </div>
  );
}
