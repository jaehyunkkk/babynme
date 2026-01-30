import apiClient from './axios';

export const createSlideshow = (groupId, data) => {
  return apiClient.post(`/groups/${groupId}/slideshows`, data);
};

export const listSlideshows = (groupId) => {
  return apiClient.get(`/groups/${groupId}/slideshows`);
};

export const getSlideshow = (groupId, slideshowId) => {
  return apiClient.get(`/groups/${groupId}/slideshows/${slideshowId}`);
};