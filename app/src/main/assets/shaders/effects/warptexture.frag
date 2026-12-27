mat2 rot2m(float a){
        
	float s = sin(a);
	float c = cos(a);
	
	return mat2(c, -s, s, c);
    }
    
    vec2 l2s( vec2 v ) {
        return (vec4(v,0.,1.)*acLayerToScreen).xy;
    }
    
   /////////////////////////
    
    
    
    void main ()
    {
            
        vec4 texColor = texture2DCv(inputImg.texture,acScreenNorm);
        vec4 texColorX = vec4(0.0,0.0,0.0,1.0) * texColor.a;
        
        vec2 umefx = acScreenNorm;
        umefx /= scale;
        umefx *= rot2m(angle*0.0174533);
        umefx += position*vec2(-1.,1.)/500.;
        
        /////////////////////////

    	vec4 result;
    	
       vec2 uv =  umefx;
       // vec2 uv =  umefx / min(acScreenSize.x, acScreenSize.y);
       // vec2 uv =  (2.0 * umefx) / min(acScreenSize.x, acScreenSize.y);
    
        for(float i = 1.0; i < AMOUNT; i++){
            uv.x += 0.6 / i * cos(i * 2.5* uv.y + progressa);
            uv.y += 0.6 / i * sin(i * 1.5 * uv.x + progressb);
        }
        
        result = vec4(vec3(0.1)/abs(sin(progressc-uv.y-uv.x)),1.0);
        
            const vec3 luminanceWeighting = vec3(0.2126, 0.7152, 0.0722);
            vec4 gradmap;
            float luminance = dot(result.rgb, luminanceWeighting);
            gradmap = mix(color1,color2,luminance)*result.a;

        
    	vec4 factor = mix(texColorX,gradmap,alpha);
    	
        vec4 resultfinal;
        if( blendMode==0 ) {                // normal
            resultfinal = (factor * bright) * texColor.a;
        } else if( blendMode==1 ) {         // multiply
            factor *= bright;
            vec4 c = factor + vec4(1.)*(1.-factor.a);
            resultfinal = vec4((texColor.rgb/texColor.a)*c.rgb,1.0) * texColor.a;
        } else if( blendMode==2 ) {         // screen
            factor *= bright;
            resultfinal = vec4( 1.-((1.-(texColor.rgb/texColor.a))*(1.-factor.rgb)),1.0) * texColor.a;
        }
            
    	gl_FragColor = resultfinal;
    }
