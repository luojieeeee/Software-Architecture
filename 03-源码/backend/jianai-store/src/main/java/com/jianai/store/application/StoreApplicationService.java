package com.jianai.store.application;

import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.result.PageResult;
import com.jianai.store.domain.Store;
import com.jianai.store.domain.StoreQuery;
import com.jianai.store.domain.StoreRepository;
import com.jianai.store.domain.StoreSlice;
import com.jianai.store.domain.StoreStatus;
import com.jianai.store.dto.CreateStoreRequest;
import com.jianai.store.dto.StorePageQuery;
import com.jianai.store.dto.StoreResponse;
import com.jianai.store.dto.UpdateStoreRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 门店档案维护和营业状态用例。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreApplicationService {

    /**
     * 注入的是 <b>domain 层定义的接口</b>，不是 MyBatis 的 Mapper。
     * 这就是依赖倒置在调用处的体现。
     */
    private final StoreRepository storeRepository;

    /**
     * 创建门店。
     *
     * <p>唯一性校验放在这里而非依赖数据库异常：能给出友好的错误码
     * {@link ErrorCode#STORE_CODE_EXISTS}，而不是把 SQLException 抛给前端。
     * 数据库的唯一索引仍然保留 —— 它是并发下的最后防线。
     */
    @Transactional
    public StoreResponse create(CreateStoreRequest request) {
        if (storeRepository.existsByCode(request.getCode())) {
            throw new BizException(ErrorCode.STORE_CODE_EXISTS);
        }
        Store store = Store.create(
                request.getCode(),
                request.getName(),
                request.getAddress(),
                request.getPhone(),
                request.getOpenTime(),
                request.getCloseTime());
        Store saved = storeRepository.save(store);
        log.info("创建门店成功 id={} code={}", saved.getId(), saved.getCode());
        return StoreResponse.from(saved);
    }

    /** 修改门店基础信息（编码不可改，见 {@link UpdateStoreRequest}） */
    @Transactional
    public StoreResponse update(Long id, UpdateStoreRequest request) {
        Store store = findOrThrow(id);
        store.setName(request.getName().strip());
        store.setAddress(request.getAddress().strip());
        store.setPhone(request.getPhone().strip());
        store.setOpenTime(request.getOpenTime());
        store.setCloseTime(request.getCloseTime());
        Store saved = storeRepository.save(store);
        log.info("修改门店成功 id={}", id);
        return StoreResponse.from(saved);
    }

    /** 查询门店详情 */
    @Transactional(readOnly = true)
    public StoreResponse getById(Long id) {
        return StoreResponse.from(findOrThrow(id));
    }

    /** 分页查询 */
    @Transactional(readOnly = true)
    public PageResult<StoreResponse> page(StorePageQuery query) {
        StoreSlice slice = storeRepository.findByPage(
                (int) query.getCurrent(),
                (int) query.getSize(),
                new StoreQuery(query.getKeyword(), query.getStatus()));
        List<StoreResponse> records = slice.content().stream()
                .map(StoreResponse::from)
                .toList();
        return PageResult.of(slice.total(), query.getCurrent(), query.getSize(), records);
    }

    /** 停业门店 */
    @Transactional
    public void close(Long id) {
        Store store = findOrThrow(id);
        store.setStatus(StoreStatus.CLOSED);
        storeRepository.save(store);
        log.info("门店停业 id={}", id);
    }

    /** 恢复营业 */
    @Transactional
    public void reopen(Long id) {
        Store store = findOrThrow(id);
        store.setStatus(StoreStatus.OPEN);
        storeRepository.save(store);
        log.info("门店恢复营业 id={}", id);
    }

    /**
     * 查询所有营业中门店（供顾客端选择门店用）。
     *
     * <p>上限 50 家：连锁门店规模下足够，同时防止误用成全表扫描。
     */
    @Transactional(readOnly = true)
    public List<StoreResponse> listOpen() {
        return storeRepository.findAllOpen(50).stream()
                .map(StoreResponse::from)
                .toList();
    }

    // ==================== 私有 ====================

    private Store findOrThrow(Long id) {
        return storeRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.STORE_NOT_FOUND));
    }
}
