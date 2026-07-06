package com.dataclean.dto;

public class AccountUpdateRequest {
    private String nickname;
    private String phone;
    private String email;
    private String avatarUrl;
    private String department;

    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
}
