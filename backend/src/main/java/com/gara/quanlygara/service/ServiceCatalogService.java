package com.gara.quanlygara.service;

import com.gara.quanlygara.validation.ServiceTypes;

import com.gara.quanlygara.validation.PriceRules;

import com.gara.quanlygara.dto.service.ServiceRequest;
import com.gara.quanlygara.dto.service.ServiceResponse;
import com.gara.quanlygara.entity.GarageService;
import com.gara.quanlygara.exception.ResourceNotFoundException;
import com.gara.quanlygara.repository.GarageServiceRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ServiceCatalogService {

    private final GarageServiceRepository serviceRepository;

    public ServiceCatalogService(GarageServiceRepository serviceRepository) {
        this.serviceRepository = serviceRepository;
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> getAll(String keyword) { return getAll(keyword, false); }

    @Transactional(readOnly = true)
    public List<ServiceResponse> getAll(String keyword, boolean includeInactive) {
        Sort sort = Sort.by(Sort.Direction.ASC, "id");
        String search = keyword == null ? "" : keyword.strip();
        if (includeInactive) return serviceRepository.findAll(sort).stream()
                .filter(s -> search.isEmpty() || s.getName().toLowerCase(java.util.Locale.ROOT).contains(search.toLowerCase(java.util.Locale.ROOT))
                        || (s.getType() != null && s.getType().toLowerCase(java.util.Locale.ROOT).contains(search.toLowerCase(java.util.Locale.ROOT))))
                .map(ServiceResponse::from).toList();
        List<GarageService> services = search.isEmpty()
                ? serviceRepository.findByActiveTrue(sort)
                : serviceRepository.findByActiveTrueAndNameContainingIgnoreCaseOrActiveTrueAndTypeContainingIgnoreCase(search, search, sort);
        return services.stream().map(ServiceResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ServiceResponse getById(Integer id) {
        return ServiceResponse.from(findEntity(id));
    }

    @Transactional
    public ServiceResponse create(ServiceRequest request) {
        GarageService service = new GarageService();
        apply(service, request);
        return ServiceResponse.from(serviceRepository.save(service));
    }

    @Transactional
    public ServiceResponse update(Integer id, ServiceRequest request) {
        GarageService service = findEntity(id);
        apply(service, request);
        return ServiceResponse.from(serviceRepository.save(service));
    }

    @Transactional
    public ServiceResponse deactivate(Integer id) {
        GarageService service = findEntity(id);
        service.setActive(false);
        return ServiceResponse.from(serviceRepository.save(service));
    }

    private GarageService findEntity(Integer id) {
        return serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dịch vụ."));
    }

    private void apply(GarageService service, ServiceRequest request) {
        service.setName(request.name());
        service.setType(ServiceTypes.normalize(request.type()));
        service.setUnitPrice(PriceRules.requireWholeThousand(request.unitPrice()));
        service.setDescription(request.description());
        if (request.active() != null) service.setActive(request.active());
    }
}
