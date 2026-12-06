package ums.service;

import ums.model.Rank;
import ums.repo.RankRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import java.util.List;

@Service(value = "RankService")
public class RankServiceImpl implements RankService {

    @Autowired
    private RankRepository rankRepository;

    @Override
    public Page<Rank> findPage(Pageable pageable) {
        return rankRepository.findAll(pageable);
    }

    //region Default Method
    @Override
    public List<Rank> findAll() {
        System.out.println("Execute...");
        return rankRepository.findAll();
    }

    @Override
    public Rank findById(Long id) {
        System.out.println("Search Single Row ....");
        return rankRepository.findById(id).orElse(null);
    }

    @Override
    public Rank save(Rank rank) {
        System.out.println("Will be Save ....");
        return rankRepository.save(rank);
    }

    @Override
    public void delete(Long id) {
        System.out.println("Will be Delete ....");
        rankRepository.deleteById(id);
    }
    //endregion

}
