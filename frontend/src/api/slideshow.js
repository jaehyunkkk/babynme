import api from './axios';

export const createSlideshow = (groupId, data) => api.post(`/groups/${groupId}/slideshows`, data);

export const getSlideshow = (groupId, slideshowId) => api.get(`/groups/${groupId}/slideshows/${slideshowId}`);

export const listSlideshows = (groupId) => api.get(`/groups/${groupId}/slideshows`);

export const exportSlideshow = (groupId, slideshowId, data) => api.post(`/groups/${groupId}/slideshows/${slideshowId}/export`, data);
