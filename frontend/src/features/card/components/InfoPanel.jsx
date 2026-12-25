import { useEffect, useRef, useState } from "react";
import { prepareCardPhoto } from "../lib/cardPhoto";
import { validateCardContacts } from "../lib/cardValidation";

const immutable = [
  ["maND", "Mã hồ sơ trên thẻ"],
  ["hoten", "Họ và tên"],
  ["ngaysinh", "Ngày sinh"],
];
const editable = [
  ["quequan", "Quê quán", 64],
  ["phone", "Số điện thoại", 10],
  ["email", "Email", 64],
];
export default function InfoPanel({ locker }) {
  const { card, profile, readProfile, api, showToast, requestPin } = locker;
  const [values, setValues] = useState({}),
    [busy, setBusy] = useState(false);
  const [photo, setPhoto] = useState(null),
    [photoBusy, setPhotoBusy] = useState(false);
  const photoSequence = useRef(0);
  useEffect(() => {
    photoSequence.current++;
    setPhoto(null);
    setPhotoBusy(false);
    return () => {
      photoSequence.current++;
    };
  }, [card.card?.id]);
  const authenticated = card.connected && card.pin.validated;
  const loaded = Boolean(profile.maND || profile.hoten);
  const canEdit = authenticated && loaded && !busy && !photoBusy;
  useEffect(() => {
    setValues(
      Object.fromEntries(editable.map(([key]) => [key, profile[key] || ""])),
    );
  }, [profile, card.card?.id]);
  const changed = editable.some(
    ([key]) => (values[key] || "") !== (profile[key] || ""),
  );
  async function save(event) {
    event.preventDefault();
    if (!canEdit || !changed) return;
    let contacts;
    try {
      contacts = validateCardContacts(values);
    } catch (error) {
      showToast(error.message, true);
      return;
    }
    setBusy(true);
    try {
      await requestPin({
        title: "Lưu thông tin lên thẻ",
        description:
          "Nhập PIN để xác nhận cập nhật quê quán, điện thoại và email.",
        onConfirm: async (pin) => {
          await api("PUT", "/api/profile", { ...contacts, pin });
          showToast(
            "Đã ghi và đọc lại thông tin trên thẻ. Phiên PIN đã kết thúc.",
          );
        },
      });
    } catch (e) {
      showToast(e.message, true);
    } finally {
      setBusy(false);
    }
  }
  async function choosePhoto(event) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file || !canEdit) return;
    const sequence = ++photoSequence.current;
    setPhotoBusy(true);
    setPhoto(null);
    try {
      const prepared = await prepareCardPhoto(file);
      if (sequence === photoSequence.current) setPhoto(prepared);
    } catch (e) {
      if (sequence === photoSequence.current) showToast(e.message, true);
    } finally {
      if (sequence === photoSequence.current) setPhotoBusy(false);
    }
  }
  async function savePhoto() {
    if (!photo || !canEdit) return;
    setPhotoBusy(true);
    try {
      await requestPin({
        title: "Lưu ảnh vào thẻ",
        description: `Xác nhận ghi ảnh JPEG ${photo.bytes} byte vào chip.`,
        onConfirm: async (pin) => {
          await api("PUT", "/api/profile/photo", { pin, anh: photo.base64 });
          setPhoto(null);
          showToast(
            "Đã lưu và kiểm tra ảnh đọc lại từ chip. Phiên PIN đã kết thúc.",
          );
        },
      });
    } catch (e) {
      showToast(e.message, true);
    } finally {
      setPhotoBusy(false);
    }
  }
  return (
    <div className="pane on card-profile-panel">
      <section className="box profile-intro">
        <div>
          <span className="station-kicker">DỮ LIỆU TRÊN SMART CARD</span>
          <h2>Thông tin chủ thẻ</h2>
          <p>Đọc trực tiếp từ chip. Hồ sơ đăng nhập được quản lý riêng.</p>
        </div>
        {authenticated && profile.anh && (
          <img
            className="profile-readonly-photo"
            src={`data:image/jpeg;base64,${profile.anh}`}
            alt="Ảnh đọc từ chip"
          />
        )}
        <span className={`tag ${authenticated ? "green" : "amber"}`}>
          {authenticated ? "Đã xác minh PIN" : "Đang khóa chỉnh sửa"}
        </span>
      </section>
      {!authenticated && (
        <div className="profile-gate" role="status">
          <b>
            {card.connected
              ? "Xác minh PIN để đọc và chỉnh sửa"
              : "Quét thẻ để bắt đầu"}
          </b>
          <p>
            {card.connected
              ? "Bấm Xác minh & đọc thẻ để mở cửa sổ nhập PIN. Các trường chỉ mở sau khi xác minh thành công."
              : "Đặt thẻ vào đầu đọc và bấm Quẹt thẻ. Sau đó xác minh PIN để truy cập thông tin trên chip."}
          </p>
        </div>
      )}
      <section className="box card-photo-editor">
        <div className="profile-section-title">
          <div>
            <h3>Ảnh trên thẻ</h3>
            <small>
              Ảnh chân dung JPEG · tối đa 4 KB · lưu mã hóa trong chip
            </small>
          </div>
          <span className="field-policy editable">Cần thẻ + PIN</span>
        </div>
        <div className="card-photo-layout">
          <div className="card-photo-preview">
            {authenticated && (photo?.preview || profile.anh) ? (
              <img
                src={photo?.preview || `data:image/jpeg;base64,${profile.anh}`}
                alt={photo ? "Ảnh mới chuẩn bị lưu" : "Ảnh hiện tại đọc từ thẻ"}
              />
            ) : (
              <span>Ảnh chân dung</span>
            )}
          </div>
          <div className="card-photo-actions">
            <p>
              Chọn ảnh có khuôn mặt ở giữa. Ảnh được cắt vuông và nén trước khi
              gửi xuống thẻ.
            </p>
            <label className={`btn ghost sm ${!canEdit ? "disabled" : ""}`}>
              Chọn ảnh
              <input
                aria-label="Chọn ảnh chân dung"
                type="file"
                accept="image/jpeg,image/png,image/webp"
                disabled={!canEdit}
                onChange={choosePhoto}
              />
            </label>
            {photo && (
              <p className="sub">
                Ảnh mới: {photo.size} × {photo.size} px ·{" "}
                {photo.bytes.toLocaleString("vi-VN")} / 4.096 byte
              </p>
            )}
            <div className="card-photo-buttons">
              <button
                type="button"
                className="btn sm"
                disabled={!photo || !canEdit}
                onClick={savePhoto}
              >
                {photoBusy ? "Đang xử lý…" : "Lưu ảnh vào thẻ"}
              </button>
              {photo && (
                <button
                  type="button"
                  className="btn ghost sm"
                  disabled={photoBusy}
                  onClick={() => setPhoto(null)}
                >
                  Bỏ ảnh mới
                </button>
              )}
            </div>
            <small>
              Ảnh cũ được giữ đến khi thẻ nhận đủ ảnh mới và kiểm tra thành
              công.
            </small>
          </div>
        </div>
      </section>
      <form
        onSubmit={save}
        onInvalid={(event) => {
          event.preventDefault();
          showToast(
            event.target.id === "card-phone"
              ? "Số điện thoại cần đúng 10 chữ số."
              : event.target.validationMessage,
            true,
          );
        }}
      >
        <section className="box">
          <div className="profile-section-title">
            <div>
              <h3>Định danh cố định</h3>
              <small>Được xác lập khi cấp thẻ</small>
            </div>
            <span className="field-policy">Chỉ đọc</span>
          </div>
          <div className="profile-fields">
            <div>
              <label htmlFor="card-public-id">Mã thẻ</label>
              <input
                id="card-public-id"
                value={card.card?.id || ""}
                disabled
                placeholder="Chưa kết nối thẻ"
              />
            </div>
            {immutable.map(([key, label]) => (
              <div key={key}>
                <label htmlFor={`card-${key}`}>
                  {label}
                  <span>Cố định</span>
                </label>
                <input
                  id={`card-${key}`}
                  value={authenticated ? profile[key] || "" : ""}
                  disabled
                  placeholder={
                    authenticated ? "Chưa đọc dữ liệu" : "Xác minh PIN để xem"
                  }
                />
              </div>
            ))}
          </div>
        </section>
        <section className="box">
          <div className="profile-section-title">
            <div>
              <h3>Thông tin được cập nhật</h3>
              <small>Chỉ quê quán, điện thoại và email</small>
            </div>
            <span className="field-policy editable">Cần thẻ + PIN</span>
          </div>
          <div className="profile-fields">
            {editable.map(([key, label, limit]) => (
              <div key={key}>
                <label htmlFor={`card-${key}`}>
                  {label}
                  <span>{canEdit ? "Có thể sửa" : "Đang khóa"}</span>
                </label>
                <input
                  id={`card-${key}`}
                  type={
                    key === "email" ? "email" : key === "phone" ? "tel" : "text"
                  }
                  value={authenticated ? values[key] || "" : ""}
                  maxLength={limit}
                  inputMode={key === "phone" ? "numeric" : undefined}
                  minLength={key === "phone" ? 10 : undefined}
                  pattern={key === "phone" ? "[0-9]{10}" : undefined}
                  disabled={!canEdit}
                  onChange={(e) =>
                    setValues((v) => ({ ...v, [key]: e.target.value }))
                  }
                  placeholder={
                    canEdit
                      ? `Nhập ${label.toLowerCase()}`
                      : "Quét thẻ, xác minh PIN và đọc dữ liệu"
                  }
                />
                <small>
                  {key === "phone"
                    ? "đúng 10 chữ số"
                    : `Tối đa ${limit} byte UTF-8`}
                </small>
              </div>
            ))}
          </div>
          <div className="profile-save">
            <span className="sub">
              Xác nhận bằng bàn phím PIN trong cửa sổ tiếp theo.
            </span>
            <button className="btn" disabled={!canEdit || !changed}>
              {busy ? "Đang xác nhận…" : "Lưu thay đổi"}
            </button>
          </div>
          <p className="sub">
            Thay đổi được ghi vào chip trước, sau đó đọc lại để cập nhật bản
            lưu. Phiên PIN kết thúc sau khi lưu.
          </p>
        </section>
      </form>
      <div className="profile-footer">
        <span>
          {loaded && authenticated
            ? "Đã đọc dữ liệu từ thẻ đang kết nối"
            : "Thông tin hiển thị sau khi đọc thẻ và xác minh PIN"}
        </span>
        <button
          className="btn ghost sm"
          disabled={busy}
          onClick={() =>
            requestPin({
              title: "Đọc thông tin thẻ",
              description:
                "Quét thẻ và xác minh PIN để đọc thông tin trực tiếp từ chip.",
              onConfirm: async (pin) => {
                await api("POST", "/api/pin/verify", { pin });
                await readProfile();
              },
            })
          }
        >
          {authenticated ? "Đọc lại từ thẻ" : "Xác minh & đọc thẻ"}
        </button>
      </div>
    </div>
  );
}
