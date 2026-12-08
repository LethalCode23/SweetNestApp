package com.dh.demo.service.impl;

import com.dh.demo.dto.*;
import com.dh.demo.entity.Category;
import com.dh.demo.entity.City;
import com.dh.demo.entity.Feature;
import com.dh.demo.entity.Hotel;
import com.dh.demo.entity.HotelImages;
import com.dh.demo.entity.HotelPolicy;
import com.dh.demo.entity.HotelType;
import com.dh.demo.entity.HotelUnit;
import com.dh.demo.entity.User;
import com.dh.demo.exception.HotelNotFoundException;
import com.dh.demo.exception.HotelTypeNotFoundException;
import com.dh.demo.exception.UserNotHostException;
import com.dh.demo.exception.UserNotFoundException;
import com.dh.demo.mapper.HotelMapper;
import com.dh.demo.repository.CategoryRepository;
import com.dh.demo.repository.CityRepository;
import com.dh.demo.repository.HotelRepository;
import com.dh.demo.repository.HotelTypeRepository;
import com.dh.demo.repository.IFeatureRepository;
import com.dh.demo.repository.IUserRepository;
import com.dh.demo.service.IFileStorageService;
import com.dh.demo.service.IHotelService;
import jakarta.persistence.EntityNotFoundException;
import com.dh.demo.specification.HotelSpecification;
import lombok.AllArgsConstructor;
import com.dh.demo.dto.response.SearchSuggestionDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@AllArgsConstructor
public class HotelService implements IHotelService {

    private final HotelRepository repository;
    private final CityRepository cityRepository;
    private final CategoryRepository categoryRepository;
    private final HotelTypeRepository hotelTypeRepository;
    private final IUserRepository userRepository;
    private final IFeatureRepository featureRepository;
    private final IFileStorageService fileStorageService;
    private final HotelMapper hotelMapper;

    @Override
    @Transactional
    public HotelDto save(HotelDto hotelDto) {

        Hotel hotel = new Hotel();

        hotel.setHotName(hotelDto.getHotName());
        hotel.setHotDescription(hotelDto.getHotDescription());
        hotel.setHotAddress(hotelDto.getHotAddress());
        hotel.setHotCost(hotelDto.getHotCost());
        hotel.setHotState(hotelDto.getHotState());
        // Sprint III - Fase 4: por defecto la reserva es inmediata. Antes era 'S' y, como el
        // form no mandaba el campo, todo hotel nuevo dejaba sus reservas en PENDING.
        hotel.setHotConfirmReq(hotelDto.getHotConfirmReq() == null ? 'N' : hotelDto.getHotConfirmReq());

        City city = cityRepository.findById(hotelDto.getHotCitSec())
                .orElseThrow(() -> new RuntimeException("City not found"));

        hotel.setType(findType(hotelDto.getTypeId()));
        hotel.setHost(findHost(hotelDto.getHostId()));

        if (hotelDto.getCategoryIds() != null && !hotelDto.getCategoryIds().isEmpty()) {

            List<Category> categories = categoryRepository.findAllById(hotelDto.getCategoryIds());
            hotel.setCategories(categories);
        }

        if (hotelDto.getFeatureIds() != null) {
            hotel.setFeatures(findFeatures(hotelDto.getFeatureIds()));
        }

        if (hotelDto.getPolicies() != null) {
            replacePolicies(hotel, hotelDto.getPolicies());
        }

        hotel.setCity(city);

        // Regla 2 (CLAUDE.md): todo alojamiento tiene >= 1 unidad. Antes solo la creaba
        // DataInitializer y los hoteles del panel quedaban sin poder reservarse.
        hotel.getUnits().add(newDefaultUnit(hotel, hotelDto.getUnitCapacity()));

        Hotel savedHotel = repository.save(hotel);

        return mapToDto(savedHotel);
    }

    private static final int DEFAULT_UNIT_CAPACITY = 2;

    /**
     * Unidad automatica de un alojamiento: nombre del hotel, precio = hotCost.
     * En tipos de una sola unidad es la unica; en multi-unidad es la primera
     * y el admin puede editarla o sumar mas desde el panel.
     */
    public static HotelUnit newDefaultUnit(Hotel hotel, Integer capacity) {

        HotelUnit unit = new HotelUnit();
        unit.setHotel(hotel);
        unit.setUniName(hotel.getHotName());
        unit.setUniCapacity(capacity == null || capacity < 1 ? DEFAULT_UNIT_CAPACITY : capacity);
        unit.setUniPrice(hotel.getHotCost());
        unit.setUniState('A');
        return unit;
    }

    private static boolean isSingleUnit(Hotel hotel) {
        return hotel.getType() != null && Character.valueOf('N').equals(hotel.getType().getTypMultiUnit());
    }


    @Override
    @Transactional(readOnly = true)
    public Optional<HotelDto> findById(Integer id) {

        return repository.findById(id).map(this::mapToDto);
    }

    @Override
    @Transactional
    public HotelDto update(Integer id, HotelDto hotelDto) {

        Hotel hotel = repository.findById(id)
                .orElseThrow(() -> new HotelNotFoundException("Hotel no found with id: " + id));

        City city = cityRepository.findById(hotelDto.getHotCitSec())
                .orElseThrow(() -> new RuntimeException("City no found"));

        hotel.setHotName(hotelDto.getHotName());
        hotel.setHotDescription(hotelDto.getHotDescription());
        hotel.setHotAddress(hotelDto.getHotAddress());
        hotel.setHotCost(hotelDto.getHotCost());
        hotel.setCity(city);
        hotel.setHotState(hotelDto.getHotState());

        if (hotelDto.getTypeId() != null) {
            hotel.setType(findType(hotelDto.getTypeId()));
        }
        if (hotelDto.getHotConfirmReq() != null) {
            hotel.setHotConfirmReq(hotelDto.getHotConfirmReq());
        }
        // Fase 2: hostId null = no cambia el anfitrion actual.
        if (hotelDto.getHostId() != null) {
            hotel.setHost(findHost(hotelDto.getHostId()));
        }

        if (hotelDto.getCategoryIds() != null && !hotelDto.getCategoryIds().isEmpty()) {

            List<Category> categories = categoryRepository.findAllById(hotelDto.getCategoryIds());
            hotel.setCategories(categories);
        }

        // null = no cambia; lista (incluso vacia) = reemplaza todas (igual que las politicas).
        if (hotelDto.getFeatureIds() != null) {
            hotel.setFeatures(findFeatures(hotelDto.getFeatureIds()));
        }

        // HU #26: null = no cambia; lista (incluso vacia) = reemplaza todas.
        if (hotelDto.getPolicies() != null) {
            replacePolicies(hotel, hotelDto.getPolicies());
        }

        // Fase 4: hoteles creados antes del arreglo pueden no tener unidad -> se crea ahora.
        // En los de una sola unidad, el precio de la unidad sigue a hotCost (mismo precio en
        // el panel, la card y el detalle).
        if (hotel.getUnits().isEmpty()) {
            hotel.getUnits().add(newDefaultUnit(hotel, hotelDto.getUnitCapacity()));
        } else if (isSingleUnit(hotel) && hotel.getUnits().size() == 1) {
            hotel.getUnits().get(0).setUniPrice(hotel.getHotCost());
        }

        Hotel updated = repository.save(hotel);

        return mapToDto(updated);
    }

    /**
     * Reemplaza las politicas del hotel por las recibidas, en ese orden (polOrder = posicion + 1).
     * Las que ya no vienen se borran por orphanRemoval.
     */
    private void replacePolicies(Hotel hotel, List<HotelPolicyDto> dtos) {

        hotel.getPolicies().clear();

        for (int i = 0; i < dtos.size(); i++) {
            HotelPolicyDto dto = dtos.get(i);
            HotelPolicy policy = new HotelPolicy();
            policy.setPolTitle(dto.getPolTitle().trim());
            policy.setPolDescription(dto.getPolDescription().trim());
            policy.setPolOrder(i + 1);
            policy.setHotel(hotel);
            hotel.getPolicies().add(policy);
        }
    }

    /**
     * Sprint III - Fase 3: las caracteristicas se cargan de la BD (entidades managed).
     * Antes se armaban con FeatureMapper.toEntity -> objetos "detached" con id, y el
     * cascade PERSIST del alta tiraba "detached entity passed to persist" (500).
     * Si algun id no existe -> 404.
     */
    private List<Feature> findFeatures(List<Integer> featureIds) {

        Set<Integer> requested = new LinkedHashSet<>(featureIds);
        List<Feature> features = featureRepository.findAllById(requested);

        if (features.size() != requested.size()) {
            Set<Integer> found = features.stream().map(Feature::getFeaSec).collect(Collectors.toSet());
            requested.removeAll(found);
            throw new EntityNotFoundException("Feature not found with id: " + requested);
        }

        return new ArrayList<>(features);
    }

    private HotelType findType(Integer typeId) {

        if (typeId == null) {
            throw new HotelTypeNotFoundException("El tipo de alojamiento es obligatorio");
        }

        return hotelTypeRepository.findById(typeId)
                .orElseThrow(() -> new HotelTypeNotFoundException("Tipo de alojamiento no encontrado con id: " + typeId));
    }

    /**
     * Anfitrion de un hotel (Fase 2): hostId null = sin anfitrion.
     * El usuario debe existir (404 / 1004) y estar marcado como anfitrion
     * con userHost='S' (409 / 1020), si no no puede ser host.
     */
    private User findHost(Long hostId) {

        if (hostId == null) {
            return null;
        }

        User user = userRepository.findById(hostId)
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado con id: " + hostId));

        if (user.getUserHost() == null || user.getUserHost() != 'S') {
            throw new UserNotHostException(
                    "El usuario no esta marcado como anfitrion (userHost='S'): " + hostId);
        }

        return user;
    }

    /**
     * Sprint III - Fase 3: ademas de las filas (imagenes, unidades y politicas caen por
     * cascade), borra los archivos fisicos de sus imagenes, recien despues del commit.
     * Si el hotel tiene reservas, el borrado falla (409) y los archivos quedan.
     */
    @Override
    @Transactional
    public void delete(Integer id) {

        Hotel hotel = repository.findById(id)
                .orElseThrow(() -> new HotelNotFoundException("Hotel no found with id: " + id));

        List<String> imageUrls = hotel.getHotelImages().stream()
                .map(HotelImages::getHotImgUrl)
                .toList();

        repository.delete(hotel);
        repository.flush(); // si hay datos dependientes, que falle aca y no se programe el borrado

        fileStorageService.deleteAfterCommit(imageUrls);
    }

    @Override
    public Page<HotelDto> findAll(Pageable pageable) {

        Page<Hotel> hotels = repository.findAll(pageable);
        return hotels.map(this::mapToDto);
    }

    @Override
    public Page<HotelDto> findByHotel(HotelFilterDto hotelFilterDto, Pageable pageable) {

        Specification<Hotel> specification = HotelSpecification.withFilters(hotelFilterDto);
        return repository.findAll(specification, pageable).map(this::mapToDto);
    }

    private HotelDto mapToDto(Hotel hotel) {
        return hotelMapper.toListDto(hotel);
    }

    @Override
    public HotelResponseDto findDetailById(Integer id) {

        Hotel hotel = repository.findById(id)
                .orElseThrow(() -> new HotelNotFoundException("Hotel no found with id: " + id));

        return hotelMapper.toDetailDto(hotel);
    }

    private static final int SUGGESTIONS_LIMIT = 10;
    private static final int SUGGESTIONS_MIN_LENGTH = 2;

    @Override
    @Transactional(readOnly = true)
    public List<SearchSuggestionDto> getSuggestions(String q) {

        if (q == null || q.trim().length() < SUGGESTIONS_MIN_LENGTH) {
            return List.of();
        }
        String term = q.trim();

        // Ciudades primero (es lo que filtra el buscador), luego hoteles hasta completar el tope.
        List<SearchSuggestionDto> result = new ArrayList<>(
                cityRepository.findSuggestions(term, PageRequest.of(0, SUGGESTIONS_LIMIT)));

        int remaining = SUGGESTIONS_LIMIT - result.size();
        if (remaining > 0) {
            result.addAll(repository.findSuggestions(term, PageRequest.of(0, remaining)));
        }
        return result;
    }
}