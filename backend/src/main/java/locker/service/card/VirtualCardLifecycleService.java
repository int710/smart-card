package locker.service.card;

import locker.persistence.entity.CardAccountEntity;
import locker.persistence.repository.CardAccountRepository;
import locker.persistence.repository.RentalRepository;
import locker.service.user.UserAccountService;
import org.springframework.stereotype.Service;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@Service
public class VirtualCardLifecycleService {
    private static final String ADMIN_MASTER_KEY = System.getenv().getOrDefault("ADMIN_MASTER_KEY", "ATBM-SMART-LOCKER-ADMIN-KEY-2026");
    private final CardAccountRepository cards;
    private final RentalRepository rentals;
    private final UserAccountService users;
    private final SmartCardService smartCard;
    private final CardIdAllocator identifiers;
    private final SecureRandom random = new SecureRandom();

    public VirtualCardLifecycleService(CardAccountRepository cards, RentalRepository rentals, UserAccountService users, SmartCardService smartCard, CardIdAllocator identifiers) {
        this.cards=cards; this.rentals=rentals; this.users=users; this.smartCard=smartCard; this.identifiers=identifiers;
    }

    /** Persist the reservation before writing the external applet; failures can resume using the same ID. */
    public synchronized Map<String,Object> provisionForProfile(String profileCode, String reader) {
        var profile = users.getProfile(profileCode);
        if (profile.username()==null) throw new IllegalArgumentException("Hãy tạo tài khoản cho hồ sơ trước khi cấp thẻ.");
        var current = cards.findByProfileCodeOrderByCreatedAtDesc(profileCode).stream()
            .filter(c -> !"REVOKED".equals(c.getLifecycleStatus())).findFirst();
        CardAccountEntity entity;
        if (current.isPresent()) {
            entity=current.get();
            if (!"PERSONALIZING".equals(entity.getLifecycleStatus())) throw new IllegalArgumentException("Hồ sơ đã được cấp thẻ. Không cấp trùng lên applet khác.");
        } else {
            CardIdAllocator.ReservedId reserved=identifiers.reserve();
            entity=new CardAccountEntity(reserved.cardId());
            entity.setChipId(reserved.chipId());
            entity.setProfileCode(profileCode); entity.setMaND(profileCode);
            entity.setHoTen(profile.fullName()); entity.setNgaySinh(profile.dateOfBirth()); entity.setQueQuan(profile.hometown());
            entity.setIssuedHometown(profile.hometown());
            entity.setPhone(profile.phone()); entity.setEmail(profile.email());
            entity.setAssignedUsername(profile.username()); entity.setLifecycleStatus("PERSONALIZING");
            entity.setActivationOtp(String.format("%06d",random.nextInt(1000000)));
            entity.setCreatedAt(Instant.now()); entity.setAdminLockSignature(signCoreIdentity(entity));
            entity=cards.saveAndFlush(entity);
        }
        Map<String,String> identity = Map.of("maND",entity.getMaND(),"hoten",entity.getHoTen(),"ngaysinh",nvl(entity.getNgaySinh()),"quequan",nvl(entity.getQueQuan()),"phone",nvl(entity.getPhone()),"email",nvl(entity.getEmail()));
        if(entity.getManagementKey()==null) {
            byte[] key=new byte[16]; random.nextBytes(key); entity.setManagementKey(HexFormat.of().formatHex(key));
            entity=cards.saveAndFlush(entity);
        }
        long revision = smartCard.provision(new SmartCardService.Ctx(),entity.getCardId(),identity,entity.getActivationOtp(),entity.getManagementKey(),reader);
        entity=getOrThrow(entity.getCardId()); // Preserve PIN state observed while personalizing the external chip.
        entity.setLifecycleStatus("ISSUED_INACTIVE"); entity.setCardRevision(revision);
        entity.setLastSeenAt(Instant.now());
        cards.saveAndFlush(entity);
        return toAdminMap(entity);
    }

    public Map<String,Object> issueToUser(String cardId, String username) {
        CardAccountEntity card=getOrThrow(cardId);
        if (card.getProfileCode()==null || !Objects.equals(username,card.getAssignedUsername()))
            throw new IllegalArgumentException("Thẻ cũ chưa gắn hồ sơ. Tạo hồ sơ và cấp lại xuống applet từ mục Người dùng.");
        if(!"PERSONALIZING".equals(card.getLifecycleStatus())) throw new IllegalArgumentException("Chỉ tiếp tục cấp đúng thẻ đang cấp dở. Thẻ đã cấp/thu hồi không được dùng để cấp một mã khác qua URL này.");
        return provisionForProfile(card.getProfileCode(),null);
    }

    public Map<String,Object> activateCard(String cardId,String otp,String pin) {
        CardAccountEntity entity=getOrThrow(cardId);
        if (!"ISSUED_INACTIVE".equals(entity.getLifecycleStatus())) throw new IllegalArgumentException("Thẻ không ở trạng thái chờ kích hoạt.");
        synchronized(smartCard) {
            SmartCardService.Ctx ctx=new SmartCardService.Ctx();
            if (!cardId.equals(smartCard.ensureCard(ctx))) throw new IllegalArgumentException("Thẻ trong đầu đọc không phải thẻ cần kích hoạt.");
            if (!"ACTIVE".equals(getOrThrow(cardId).getLifecycleStatus())) smartCard.createPin(ctx,pin,otp);
        }
        return toUserMap(getOrThrow(cardId));
    }

    public Map<String,Object> updateExtendedData(String cardId,Map<String,Object> body) {
        if (body.keySet().stream().anyMatch(key -> !Set.of("pin","phone","email","quequan").contains(key)))
            throw new IllegalArgumentException("Chỉ được sửa điện thoại, email và quê quán khi có thẻ và PIN.");
        synchronized(smartCard) {
            SmartCardService.Ctx ctx=new SmartCardService.Ctx();
            if (!cardId.equals(smartCard.ensureCard(ctx))) throw new IllegalArgumentException("Hãy đặt đúng thẻ của bạn trong đầu đọc.");
            smartCard.updateExtended(ctx,body);
        }
        return toUserMap(getOrThrow(cardId));
    }

    public Map<String,Object> syncForUser(String cardId,Object pin) {
        synchronized(smartCard) {
            SmartCardService.Ctx ctx=new SmartCardService.Ctx();
            if(!cardId.equals(smartCard.ensureCard(ctx))) throw new IllegalArgumentException("Hãy đặt đúng thẻ của bạn trong đầu đọc.");
            smartCard.syncArchive(ctx,pin);
        }
        return toUserMap(getOrThrow(cardId));
    }

    public List<Map<String,Object>> listAllForAdmin() { return listAllForAdmin(false); }
    public List<Map<String,Object>> listAllForAdmin(boolean includeDeleted) {
        return cards.findAll().stream().filter(c->c.getLifecycleStatus()!=null && (includeDeleted || c.getDeletedAt()==null))
            .sorted(Comparator.comparing(CardAccountEntity::getCreatedAt,Comparator.nullsLast(Comparator.reverseOrder())))
            .map(this::toAdminMap).toList();
    }
    public List<Map<String,Object>> listForProfile(String profileCode) {
        return cards.findByProfileCodeOrderByCreatedAtDesc(profileCode).stream().map(this::toUserMap).toList();
    }
    public CardAccountEntity requireOwner(String cardId,String profileCode) {
        CardAccountEntity card=getOrThrow(cardId);
        if (!profileCode.equals(card.getProfileCode())) throw new locker.service.user.UserForbiddenException("Bạn không có quyền truy cập thẻ này.");
        return card;
    }

    public synchronized Map<String,Object> adminAction(String cardId,String action) {
        CardAccountEntity entity=getOrThrow(cardId);
        if ("verify-integrity".equals(action)) return toAdminMap(entity);
        if ("delete".equals(action)) {
            if(!"REVOKED".equals(entity.getLifecycleStatus())) throw new IllegalArgumentException("Thu hồi thẻ trước khi xóa khỏi danh sách. Lịch sử giao dịch vẫn được giữ.");
            requireNoOpenRentals(cardId); entity.setDeletedAt(Instant.now()); cards.saveAndFlush(entity); return toAdminMap(entity);
        }
        if("unarchive".equals(action)) { entity.setDeletedAt(null); cards.saveAndFlush(entity); return toAdminMap(entity); }
        if(entity.getDeletedAt()!=null) throw new IllegalArgumentException("Khôi phục thẻ khỏi danh sách đã xóa trước khi thao tác.");
        if("revoke".equals(action)) {
            requireNoOpenRentals(cardId);
            // Failed/legacy reservations were never usable. They can be cancelled without touching an applet.
            if(entity.getManagementKey()==null || "PERSONALIZING".equals(entity.getLifecycleStatus())) {
                entity.setLifecycleStatus("REVOKED"); entity.setActivationOtp(null); cards.saveAndFlush(entity); return toAdminMap(entity);
            }
        }
        if("REVOKED".equals(entity.getLifecycleStatus()) && !"restore".equals(action)) throw new IllegalArgumentException("Thẻ đã thu hồi. Dùng Khôi phục nếu cần mở lại đúng thẻ.");
        if("restore".equals(action)) {
            if(!"REVOKED".equals(entity.getLifecycleStatus())) throw new IllegalArgumentException("Chỉ khôi phục thẻ đã thu hồi.");
            boolean conflict=cards.findByProfileCodeOrderByCreatedAtDesc(entity.getProfileCode()).stream().anyMatch(c->!c.getCardId().equals(cardId) && !"REVOKED".equals(c.getLifecycleStatus()));
            if(conflict) throw new IllegalArgumentException("Hồ sơ đã có thẻ mới; không khôi phục thêm thẻ cũ.");
        }
        String otp="reset-pin".equals(action)?String.format("%06d",random.nextInt(1000000)):null;
        var result=smartCard.manageCard(new SmartCardService.Ctx(),cardId,entity.getManagementKey(),action,otp);
        entity=cards.findById(cardId).orElseThrow();
        int state=((Number)result.get("appletState")).intValue();
        entity.setLifecycleStatus(switch(state) {case 1->"ISSUED_INACTIVE";case 2->"ACTIVE";case 3->"LOCKED";case 4->"REVOKED";default->throw new IllegalStateException("Applet trả trạng thái không hợp lệ.");});
        if("reset-pin".equals(action)) {entity.setActivationOtp(otp);entity.setActivatedAt(null);}
        // Keep an inactive card's activation code during revocation so an explicit restore can resume activation.
        if("reset-pin".equals(action)) {entity.setPinHash(null);entity.setPinSalt(null);entity.setFailedPinAttempts(0);}
        entity.setCardRevision(((Number)result.get("revision")).longValue());
        cards.saveAndFlush(entity); return toAdminMap(entity);
    }

    private void requireNoOpenRentals(String cardId) {
        if(rentals.countOpenByCardId(cardId,List.of(locker.persistence.entity.RentalEntity.Status.ACTIVE,locker.persistence.entity.RentalEntity.Status.PAYMENT_PENDING,locker.persistence.entity.RentalEntity.Status.RETRIEVAL_PENDING))>0)
            throw new IllegalArgumentException("Thẻ còn lượt thuê đang mở. Hoàn tất hoặc đối soát trước khi thu hồi/xóa.");
    }

    private CardAccountEntity getOrThrow(String id) { return cards.findById(id).orElseThrow(()->new IllegalArgumentException("Không tìm thấy thẻ.")); }

    private String signCoreIdentity(CardAccountEntity c) {
        try {
            String payload = String.join("|",
                    nvl(c.getCardId()), nvl(c.getMaND()), nvl(c.getHoTen()),
                    nvl(c.getNgaySinh()), nvl(c.getIssuedHometown()), nvl(c.getProfileCode()));
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(ADMIN_MASTER_KEY.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Lỗi ký HMAC dữ liệu gốc", e);
        }
    }

    private boolean verifyCoreIdentity(CardAccountEntity c) {
        if (c.getAdminLockSignature() == null) return false;
        return c.getAdminLockSignature().equals(signCoreIdentity(c));
    }


    private Map<String,Object> toAdminMap(CardAccountEntity c) {
        var value=toUserMap(c);
        value.putAll(CardPinStatus.view(c));
        value.put("cryptoProtocol",c.getCryptoProtocol());value.put("rsaFingerprint",c.getRsaFingerprint());
        value.put("supportsManagement",c.getManagementKey()!=null && c.getCardRevision()!=null && !"PERSONALIZING".equals(c.getLifecycleStatus()));
        value.put("activationOtp",Set.of("PERSONALIZING","ISSUED_INACTIVE").contains(nvl(c.getLifecycleStatus()))?c.getActivationOtp():null);
        return value;
    }
    private Map<String,Object> toUserMap(CardAccountEntity c) {
        Map<String,Object> value=new LinkedHashMap<>();
        value.put("cardId",c.getCardId()); value.put("profileCode",c.getProfileCode()); value.put("maND",c.getMaND());
        value.put("hoTen",c.getHoTen()); value.put("ngaySinh",c.getNgaySinh()); value.put("queQuan",c.getQueQuan());
        value.put("lifecycleStatus",c.getLifecycleStatus()); value.put("assignedUsername",c.getAssignedUsername());
        value.put("integrityValid",verifyCoreIdentity(c)); value.put("phone",c.getPhone()); value.put("email",c.getEmail());
        value.put("balance",c.getBalance()); value.put("lastSyncedAt",c.getLastSyncedAt()); value.put("createdAt",c.getCreatedAt());
        value.put("activatedAt",c.getActivatedAt()); value.put("deletedAt",c.getDeletedAt());
        return value;
    }
    private static String nvl(String value) { return value==null?"":value; }
}
