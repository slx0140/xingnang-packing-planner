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
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 天气服务：主源为 Open-Meteo 免费预报接口（无需 Key），主源不可用时尝试备用源 wttr.in（免费、覆盖今天起 3 天）。
 * 两个来源都失败、目的地未找到或日期超出预报范围时返回 SEASON_FALLBACK，不编造天气数据。
 */
@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    @Value("${app.weather.enabled:true}")
    private boolean enabled;

    @Value("${app.weather.connect-timeout-ms:1500}")
    private int connectTimeoutMs;

    @Value("${app.weather.read-timeout-ms:2500}")
    private int readTimeoutMs;

    @Value("${app.weather.forecast-days:15}")
    private int forecastDays;

    @Value("${app.weather.geocoding-url:https://geocoding-api.open-meteo.com/v1/search}")
    private String geocodingUrl;

    @Value("${app.weather.forecast-url:https://api.open-meteo.com/v1/forecast}")
    private String forecastUrl;

    @Value("${app.weather.backup-enabled:true}")
    private boolean backupEnabled;

    @Value("${app.weather.backup-url:https://wttr.in}")
    private String backupUrl;

    @Value("${app.weather.backup-connect-timeout-ms:1500}")
    private int backupConnectTimeoutMs;

    @Value("${app.weather.backup-read-timeout-ms:4000}")
    private int backupReadTimeoutMs;

    @Value("${app.weather.backup-forecast-days:3}")
    private int backupForecastDays;

    @Autowired
    private ObjectMapper objectMapper;

    private RestTemplate restTemplate;
    private RestTemplate backupRestTemplate;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        this.restTemplate = new RestTemplate(factory);

        SimpleClientHttpRequestFactory backupFactory = new SimpleClientHttpRequestFactory();
        backupFactory.setConnectTimeout(backupConnectTimeoutMs);
        backupFactory.setReadTimeout(backupReadTimeoutMs);
        this.backupRestTemplate = new RestTemplate(backupFactory);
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

        String primaryReason = null;
        Double latitude = null;
        Double longitude = null;
        try {
            JsonNode location = geocode(destination);
            if (location == null) {
                primaryReason = "未找到目的地坐标";
            } else {
                latitude = location.path("latitude").asDouble();
                longitude = location.path("longitude").asDouble();
                WeatherVO live = fetchForecast(latitude, longitude, start, end);
                if (Boolean.TRUE.equals(live.getLive())) {
                    return live;
                }
                primaryReason = live.getFallbackReason();
            }
        } catch (Exception e) {
            log.warn("主天气源获取失败，尝试备用源：{}", e.getMessage());
            primaryReason = "天气服务暂时不可用";
        }

        if (backupEnabled) {
            WeatherVO backup = fetchBackup(destination, latitude, longitude, start, end, today);
            if (backup != null) {
                return backup;
            }
        }
        return fallback(primaryReason == null ? "天气服务暂时不可用" : primaryReason);
    }

    private WeatherVO fetchForecast(double latitude, double longitude, LocalDate start, LocalDate end) throws Exception {
        URI uri = UriComponentsBuilder.fromHttpUrl(forecastUrl)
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
            URI uri = UriComponentsBuilder.fromHttpUrl(geocodingUrl)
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

    private WeatherVO fetchBackup(String destination, Double latitude, Double longitude,
                                  LocalDate start, LocalDate end, LocalDate today) {
        if (start.isBefore(today) || end.isAfter(today.plusDays(Math.max(backupForecastDays, 1) - 1))) {
            return null;
        }
        try {
            String path = (latitude != null && longitude != null)
                    ? String.format(Locale.ROOT, "%.4f,%.4f", latitude, longitude)
                    : destination;
            URI uri = UriComponentsBuilder.fromHttpUrl(backupUrl)
                    .pathSegment(path)
                    .queryParam("format", "j1")
                    .queryParam("lang", "zh")
                    .build()
                    .encode()
                    .toUri();
            String body = backupRestTemplate.getForObject(uri, String.class);
            return parseBackup(body, start, end);
        } catch (Exception e) {
            log.warn("备用天气源获取失败，降级为季节规则：{}", e.getMessage());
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

    private WeatherVO parseBackup(String body, LocalDate start, LocalDate end) throws Exception {
        if (body == null) {
            return null;
        }
        JsonNode weather = objectMapper.readTree(body).path("weather");
        if (!weather.isArray() || weather.size() == 0) {
            return null;
        }
        Set<LocalDate> covered = new HashSet<>();
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        boolean hasRain = false;
        boolean hasSnow = false;
        boolean allClear = true;
        boolean anyCloud = false;
        boolean anyFog = false;
        for (JsonNode day : weather) {
            LocalDate date;
            try {
                date = LocalDate.parse(day.path("date").asText());
            } catch (Exception e) {
                continue;
            }
            if (date.isBefore(start) || date.isAfter(end)) {
                continue;
            }
            String maxText = day.path("maxtempC").asText("").trim();
            String minText = day.path("mintempC").asText("").trim();
            if (maxText.isEmpty() || minText.isEmpty()) {
                return null;
            }
            double hi;
            double lo;
            try {
                hi = Double.parseDouble(maxText);
                lo = Double.parseDouble(minText);
            } catch (NumberFormatException e) {
                return null;
            }
            JsonNode hourly = day.path("hourly");
            if (!hourly.isArray() || hourly.size() == 0) {
                return null;
            }
            for (JsonNode hour : hourly) {
                String codeText = hour.path("weatherCode").asText("").trim();
                if (codeText.isEmpty()) {
                    return null;
                }
                int code;
                try {
                    code = Integer.parseInt(codeText);
                } catch (NumberFormatException e) {
                    return null;
                }
                if (isBackupRain(code)) {
                    hasRain = true;
                }
                if (isBackupSnow(code)) {
                    hasSnow = true;
                }
                if (code != 113) {
                    allClear = false;
                }
                if (code == 116 || code == 119 || code == 122) {
                    anyCloud = true;
                }
                if (isBackupFog(code)) {
                    anyFog = true;
                }
            }
            min = Math.min(min, lo);
            max = Math.max(max, hi);
            covered.add(date);
        }
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            if (!covered.contains(cursor)) {
                return null;
            }
            cursor = cursor.plusDays(1);
        }
        if (covered.isEmpty()) {
            return null;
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
        vo.setSource("LIVE_BACKUP");
        vo.setLive(true);
        vo.setMessage("已结合目的地天气（备用源）：" + summary);
        vo.setText(summary);
        vo.setTempMin(tempMin);
        vo.setTempMax(tempMax);
        vo.setRainy(hasRain || hasSnow);
        return vo;
    }

    /** wttr.in 使用 WWO 天气代码，这里按现象归到与主源一致的中文分类 */
    private boolean isBackupRain(int code) {
        return code == 176 || code == 185 || code == 263 || code == 266 || code == 281 || code == 284
                || code == 293 || code == 296 || code == 299 || code == 302 || code == 305 || code == 308
                || code == 311 || code == 314 || code == 353 || code == 356 || code == 359
                || code == 362 || code == 365 || code == 386 || code == 389;
    }

    private boolean isBackupSnow(int code) {
        return code == 179 || code == 182 || code == 227 || code == 230 || code == 317 || code == 320
                || code == 323 || code == 326 || code == 329 || code == 332 || code == 335 || code == 338
                || code == 350 || code == 362 || code == 365 || code == 368 || code == 371 || code == 374
                || code == 377 || code == 392 || code == 395;
    }

    private boolean isBackupFog(int code) {
        return code == 143 || code == 248 || code == 260;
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
