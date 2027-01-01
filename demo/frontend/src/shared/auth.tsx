import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import { Navigate } from 'react-router-dom';
import { api, ApiError, type User } from './api';
import { ErrorBox, Loading } from './feedback';
export const Auth = createContext<{user: User|null; ready: boolean; refresh: () => Promise<void>}>({user:null,ready:false,refresh:async()=>{}});
export function AuthProvider({children}:{children:ReactNode}) {
  const [user,setUser]=useState<User|null>(null),[ready,setReady]=useState(false),[error,setError]=useState<unknown>();
  async function refresh() {
    try { setUser(await api<User>('/me'));setError(undefined); }
    catch(e) {
      if(e instanceof ApiError && e.status===401) {setUser(null);setError(undefined);}
      else {setError(e);throw e;}
    } finally {setReady(true);}
  }
  useEffect(()=>{void refresh().catch(()=>{});},[]);
  return <Auth.Provider value={{user,ready,refresh}}>
    {error ? <div className="global-error"><ErrorBox error={error}/><button onClick={()=>void refresh().catch(()=>{})}>↻</button></div> : null}
    {children}
  </Auth.Provider>;
}
export function RequireAuth({children}:{children:ReactNode}) {
  const {user,ready}=useContext(Auth);if(!ready) return <Loading/>;
  return user ? children : <Navigate to="/login" replace/>;
}
