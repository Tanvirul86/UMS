package ums.service;

import ums.model.Rank;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface RankService {

    Page<Rank> findPage(Pageable pageable);

    //region Default Method
    List<Rank> findAll();

    Rank findById(Long id);

    Rank save(Rank rank);

    void delete(Long id);
    //endregion
}
