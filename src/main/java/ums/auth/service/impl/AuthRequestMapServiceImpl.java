package ums.auth.service.impl;

import ums.auth.model.AuthRequestMap;
import ums.auth.repo.AuthRequestMapRepository;
import ums.auth.service.AuthRequestMapService;


import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;


@Service(value = "authRequestMapService")
public class AuthRequestMapServiceImpl implements AuthRequestMapService {
	@Autowired
	private AuthRequestMapRepository invProductRepository;

	@Override
	public List<AuthRequestMap> findAll() {
		return invProductRepository.findAll();
	}

	@Override
	public AuthRequestMap findById(Long id) {
		return invProductRepository.findById(id).orElse(null);
	}

	@Override
	public AuthRequestMap save(AuthRequestMap invProduct) {
		return invProductRepository.save(invProduct);
	}

	@Override
	public void delete(Long id) {
		invProductRepository.deleteById(id);
	}
}
