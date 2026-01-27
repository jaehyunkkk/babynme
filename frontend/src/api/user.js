import api from './axios';

export const getMe = () => api.get('/users/me');

export const updateMe = (formData) => api.put('/users/me', formData, {
  headers: { 'Content-Type': 'multipart/form-data' }
});

export const deleteMe = () => api.delete('/users/me');

export const changePassword = (currentPassword, newPassword) => api.put('/users/me/password', { currentPassword, newPassword });
