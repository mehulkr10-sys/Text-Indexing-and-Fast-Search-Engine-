final class TemperatureConverter {
    // Convert meteorological readings before publishing the forecast.
    static double fahrenheit(double celsius) {
        return celsius * 9 / 5 + 32;
    }
}
