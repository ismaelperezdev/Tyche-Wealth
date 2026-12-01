export interface HttpApiError {
  status: number;
  body: {
    code?: string;
    type?: string;
    description?: string;
  };
}
