package com.fitnationclub.api.security;

import com.fitnationclub.api.entity.User;
import com.fitnationclub.api.repository.MemberRepository;
import com.fitnationclub.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final MemberRepository memberRepository;

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        String clean = identifier.trim();

        User user = userRepository.findByUsernameIgnoreCase(clean)
            .or(() -> userRepository.findByEmailIgnoreCase(clean))
            .or(() -> memberRepository.findWithUserByMemberCode(clean).map(m -> m.getUser()))
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + clean));

        return new UserPrincipal(user);
    }
}
