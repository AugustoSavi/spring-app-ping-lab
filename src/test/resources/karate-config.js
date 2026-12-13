(function fn() {
  var baseUrl = 'http://127.0.0.1:8080';
  try {
    var fromProperty = karate.properties['baseUrl'];
    if (fromProperty) {
      baseUrl = fromProperty;
    }
  } catch (e) {
    // karate.properties unavailable: keep the default above.
  }
  return { baseUrl: baseUrl };
})
