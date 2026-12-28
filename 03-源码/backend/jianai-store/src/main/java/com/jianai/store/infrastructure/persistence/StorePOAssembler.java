package com.jianai.store.infrastructure.persistence;

import com.jianai.store.domain.Store;
import com.jianai.store.domain.StoreStatus;
import org.springframework.stereotype.Component;

/**
 * Store 领域对象 ⇄ StorePO 转换器。
 *
 * <p><b>为什么单独抽一个类而不是在 RepositoryImpl 里写私有方法：</b>
 * 1. 转换规则是持久化关注点，应可独立测试（给 PO 给字段，断言领域对象）
 * 2. RepositoryImpl 因此只保留「仓储编排」逻辑，可读性更好
 * 3. 将来若引入 MapStruct 等代码生成，替换点集中
 */
@Component
public class StorePOAssembler {

    /** PO → 领域对象。未知状态码视为 CLOSED（保守：拿不准就不允许预约）。 */
    public Store toDomain(StorePO po) {
        if (po == null) {
            return null;
        }
        StoreStatus status = StoreStatus.fromCode(po.getStatus());
        return Store.restore(
                po.getId(),
                po.getCode(),
                po.getName(),
                po.getAddress(),
                po.getPhone(),
                po.getOpenTime(),
                po.getCloseTime(),
                status == null ? StoreStatus.CLOSED : status,
                po.getCreatedAt(),
                po.getUpdatedAt()
        );
    }

    /** 领域对象 → PO（新增场景，不带 id/version/审计字段）。 */
    public StorePO toNewPO(Store store) {
        StorePO po = new StorePO();
        po.setCode(store.getCode());
        po.setName(store.getName());
        po.setAddress(store.getAddress());
        po.setPhone(store.getPhone());
        po.setOpenTime(store.getOpenTime());
        po.setCloseTime(store.getCloseTime());
        po.setStatus(store.getStatus().getCode());
        return po;
    }

    /**
     * 把领域对象的可变字段同步到已存在的 PO 上（更新场景）。
     *
     * <p>刻意**不**覆盖 id / version / createdAt / deleted ——
     * 这些是持久化层的状态，领域对象无权决定。
     */
    public void applyToExistingPO(Store store, StorePO po) {
        po.setCode(store.getCode());
        po.setName(store.getName());
        po.setAddress(store.getAddress());
        po.setPhone(store.getPhone());
        po.setOpenTime(store.getOpenTime());
        po.setCloseTime(store.getCloseTime());
        po.setStatus(store.getStatus().getCode());
    }
}
