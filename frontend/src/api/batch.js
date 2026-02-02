import api from './axios';

export const runTagClustering = (groupId) => api.post(`/groups/${groupId}/collections/clustering:run`);
