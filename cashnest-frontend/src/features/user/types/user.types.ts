export interface SignupRequest {
  email: string;
  password: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface SignupResponse {
  id: number;
  email: string;
}

export interface Me {
  id: number;
  email: string;
}
