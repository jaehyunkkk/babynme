import api from './axios';

export const login = (email, password) => api.post('/auth/login', { email, password });

export const signup = (formData) => api.post('/auth/signup', formData, {
  headers: { 'Content-Type': 'multipart/form-data' }
});

export const logout = () => api.post('/auth/logout');
