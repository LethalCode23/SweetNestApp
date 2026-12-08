package com.dh.demo.dto;

import jakarta.validation.Valid;
import lombok.Getter;
import lombok.Setter;
import java.util.List;

@Getter
@Setter
public class HotelDto {

    private Integer hotSec;
    private String hotName;
    private String hotDescription;
    private String hotAddress;
    private int hotCost;
    private Character hotState;
    private Integer hotCitSec;
    private String hotCitName;
    private Integer typeId;
    private String typeName;
    /** Anfitrion del hotel (users.userSec). Null = sin asignar. */
    private Long hostId;
    /** 'S' la reserva requiere confirmacion, 'N' reserva inmediata (default al crear). */
    private Character hotConfirmReq;
    /**
     * Solo al crear: capacidad (huespedes) de la unidad que se genera automaticamente.
     * Null = 2. La unidad nace con el nombre del hotel y uniPrice = hotCost.
     */
    private Integer unitCapacity;
    private List<HotelImagesDto> hotelImagesUrl;
    private List<Integer> categoryIds;
    private List<Integer> featureIds;
    private List<CategoryDto> categories;
    private List<FeatureDto> features;
    /**
     * Politicas de uso (HU #26), en orden. Al guardar: null = no cambia,
     * lista (incluso vacia) = reemplaza todas las del hotel.
     */
    @Valid
    private List<HotelPolicyDto> policies;
    /** HU #28 (solo respuesta): promedio y cantidad de valoraciones para las cards. */
    private double ratingAvg;
    private int ratingCount;

    public HotelDto() {

    }

    public HotelDto(Integer hotSec, String hotName, String hotDescription, String hotAddress, int hotCost, Character hotState,
                    Integer hotCitSec, String hotCitName) {

        this.hotSec = hotSec;
        this.hotName = hotName;
        this.hotDescription = hotDescription;
        this.hotAddress = hotAddress;
        this.hotCost = hotCost;
        this.hotState = hotState;
        this.hotCitSec = hotCitSec;
        this.hotCitName = hotCitName;
    }

    public HotelDto(Integer hotSec, String hotName, String hotDescription, String hotAddress, int hotCost, Character hotState,
                    Integer hotCitSec, String hotCitName, List<HotelImagesDto> hotelImagesUrl, List<Integer> categoryIds,
                    List<CategoryDto> categories, List<FeatureDto> features) {

        this.hotSec = hotSec;
        this.hotName = hotName;
        this.hotDescription = hotDescription;
        this.hotAddress = hotAddress;
        this.hotCost = hotCost;
        this.hotState = hotState;
        this.hotCitSec = hotCitSec;
        this.hotelImagesUrl = hotelImagesUrl;
        this.categoryIds = categoryIds;
        this.categories = categories;
        this.hotCitName = hotCitName;
        this.features = features;
    }
}