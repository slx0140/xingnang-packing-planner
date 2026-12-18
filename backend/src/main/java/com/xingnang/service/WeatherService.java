package com.xingnang.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xingnang.entity.Trip;
import com.xingnang.exception.BizException;
import com.xingnang.vo.WeatherVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import javax.annotation.PostConstruct;
import java.net.URI;
import java.time.LocalDate;

/**
 * 天气服务：调用 Open-Meteo 免费预报接口（无需 Key）。
 * 任何失败、超时、目的地未找到或日期超出预报范围，均返回 SEASON_FALLBACK，不编造天气数据。
 */
@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final String GEO_URL = "https://geocoding-api.open-meteo.com/v1/search";
    private static final String FORECAST_URL = "https://api.open-meteo.com/v1/forecast";

    @Value("${app.weather.enabled:true}")
    private boolean enabled;

    @Value("${app.weather.connect-timeout-ms:1500}")
    private int connectTimeoutMs;

    @Value("${app.weather.read-timeout-ms:2500}")
    private int readTimeoutMs;

    @Value("${app.weather.forecast-days:15}")
    private int forecastDays;

    @Autowired
    private ObjectMapper objectMapper;

    private RestTemplate restTemplate;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        this.restTemplate = new RestTemplate(factory);
    }

    public WeatherVO resolve(Trip trip) {
        if (!enabled) {
            return fallback("天气服务未启用");
        }
        String destination = trip.getDestination() == null ? "" : trip.getDestination().trim();
        if (destination.length() == 0) {
            return fallback("未填写目的地");
        }
        LocalDate today = LocalDate.now();
        LocalDate start = trip.getStartDate();
        LocalDate end = trip.getEndDate();
        if (start == null || end == null) {
            return fallback("行程日期不完整");
        }
        if (start.isBefore(today.minusDays(1)) || end.isAfter(today.plusDays(forecastDays))) {
            return fallback("出行日期不在天气预报范围内");
        }
        try {
            JsonNode location = geocode(destination);
            if (location == null) {
                return fallback("未找到目的地坐标");
            }
            double latitude = location.path("latitude").asDouble();
            double longitude = location.path("longitude").asDouble();
            URI uri = UriComponentsBuilder.fromHttpUrl(FORECAST_URL)
                    .queryParam("latitude", latitude)
                    .queryParam("longitude", longitude)
                    .queryParam("daily", "weather_code,temperature_2m_max,temperature_2m_min")
                    .queryParam("timezone", "auto")
                    .queryParam("start_date", start.toString())
                    .queryParam("end_date", end.toString())
                    .build()
                    .encode()
                    .toUri();
            String body = restTemplate.getForObject(uri, String.class);
            return parseForecast(body);
        } catch (Exception e) {
            log.warn("天气获取失败，降级为季节规则：{}", e.getMessage());
            return fallback("天气服务暂时不可用");
        }
    }

    private JsonNode geocode(String destination) {
        JsonNode node = requestGeocode(destination);
        if (node == null && destination.endsWith("市") && destination.length() > 1) {
            node = requestGeocode(destination.substring(0, destination.length() - 1));
        }
        return node;
    }

    private JsonNode requestGeocode(String name) {
        try {
            URI uri = UriComponentsBuilder.fromHttpUrl(GEO_URL)
                    .queryParam("name", name)
                    .queryParam("count", 1)
                    .queryParam("language", "zh")
                    .queryParam("format", "json")
                    .build()
                    .encode()
                    .toUri();
            String body = restTemplate.getForObject(uri, String.class);
            if (body == null) {
                return null;
            }
            JsonNode root = objectMapper.readTree(body);
            JsonNode results = root.path("results");
            if (!results.isArray() || results.size() == 0) {
                return null;
            }
            return results.get(0);
        } catch (Exception e) {
            log.warn("目的地坐标查询失败（{}）：{}", name, e.getMessage());
            return null;
        }
    }

    private WeatherVO parseForecast(String body) throws Exception {
        if (body == null) {
            return fallback("天气服务返回为空");
        }
        JsonNode daily = objectMapper.readTree(body).path("daily");
        JsonNode codes = daily.path("weather_code");
        JsonNode maxs = daily.path("temperature_2m_max");
        JsonNode mins = daily.path("temperature_2m_min");
        if (!codes.isArray() || !maxs.isArray() || !mins.isArray() || codes.size() == 0
                || mins.size() != codes.size() || maxs.size() != codes.size()) {
            return fallback("天气数据格式异常");
        }
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        boolean hasRain = false;
        boolean hasSnow = false;
        boolean allClear = true;
        boolean anyCloud = false;
        boolean anyFog = false;
        for (int i = 0; i < codes.size(); i++) {
            int code = codes.get(i).asInt(-1);
            double lo = mins.get(i).asDouble(Double.NaN);
            double hi = maxs.get(i).asDouble(Double.NaN);
            if (Double.isNaN(lo) || Double.isNaN(hi)) {
                return fallback("天气数据不完整");
            }
            min = Math.min(min, lo);
            max = Math.max(max, hi);
            if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82) || (code >= 95 && code <= 99)) {
                hasRain = true;
            }
            if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
                hasSnow = true;
            }
            if (code == 0) {
                anyCloud = anyCloud;
            } else {
                allClear = false;
            }
            if (code == 1 || code == 2) {
                anyCloud = true;
            }
            if (code == 3) {
                anyCloud = true;
            }
            if (code == 45 || code == 48) {
                anyFog = true;
            }
        }
        String text;
        if (hasRain && hasSnow) {
            text = "有雨雪";
        } else if (hasSnow) {
            text = "有雪";
        } else if (hasRain) {
            text = "有雨";
        } else if (allClear) {
            text = "晴";
        } else if (anyCloud) {
            text = "多云";
        } else if (anyFog) {
            text = "有雾";
        } else {
            text = "多云";
        }
        int tempMin = (int) Math.floor(min);
        int tempMax = (int) Math.ceil(max);
        String temp = tempMin + "~" + tempMax + "℃";
        String summary = text + "，" + temp;

        WeatherVO vo = new WeatherVO();
        vo.setSource("LIVE");
        vo.setLive(true);
        vo.setMessage("已结合目的地天气：" + summary);
        vo.setText(summary);
        vo.setTempMin(tempMin);
        vo.setTempMax(tempMax);
        vo.setRainy(hasRain || hasSnow);
        return vo;
    }

    private WeatherVO fallback(String reason) {
        WeatherVO vo = new WeatherVO();
        vo.setSource("SEASON_FALLBACK");
        vo.setLive(false);
        vo.setMessage("未获取到天气，已按季节规则生成");
        vo.setText(null);
        vo.setTempMin(null);
        vo.setTempMax(null);
        vo.setRainy(null);
        vo.setFallbackReason(reason);
        return vo;
    }

    /** 供控制器直接按旅行取天气；行程不存在时由 TripGuard 提前拦截 */
    public WeatherVO resolveOrThrow(Trip trip) {
        if (trip == null) {
            throw new BizException(404, "旅行不存在");
        }
        return resolve(trip);
    }
}
