import axios from 'axios';

export const api = axios.create({
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
});

// skeleton: the instance without interceptors used for token refresh (xsrf settings and the interceptor come later)
export const refreshClient = axios.create();
