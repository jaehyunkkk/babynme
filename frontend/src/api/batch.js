import api from './axios';

export const runTagClustering = () => api.post('/batch/clustering/tags');
