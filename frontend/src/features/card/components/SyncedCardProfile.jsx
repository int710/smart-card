export default function SyncedCardProfile({ card }) {
  return (
    <div className="synced-card-profile">
      {card.anh && (
        <img src={`data:image/jpeg;base64,${card.anh}`} alt="Ảnh chủ thẻ" />
      )}
      <dl>
        {[
          ["Chủ thẻ", card.hoTen],
          ["Ngày sinh", card.ngaySinh],
          ["Quê quán", card.queQuan],
          ["Điện thoại", card.phone],
          ["Email", card.email],
          [
            "Đồng bộ gần nhất",
            card.lastSyncedAt &&
              new Date(card.lastSyncedAt).toLocaleString("vi-VN"),
          ],
        ].map(([label, value]) => (
          <div key={label}>
            <dt>{label}</dt>
            <dd>{value || "—"}</dd>
          </div>
        ))}
      </dl>
    </div>
  );
}
